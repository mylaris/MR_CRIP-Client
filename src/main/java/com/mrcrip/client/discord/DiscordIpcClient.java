package com.mrcrip.client.discord;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight, zero-dependency Discord Rich Presence IPC client.
 * <p>
 * To connect to your Discord application, create one named "MR_CRIP Client"
 * in the Discord Developer Portal (https://discord.com/developers/applications)
 * and replace {@link #CLIENT_ID} with its Application ID.
 */
public class DiscordIpcClient {
	/**
	 * Discord Application ID from Discord Developer Portal.
	 */
	public static final String CLIENT_ID = "1587060125225590887";
	public static final String LARGE_IMAGE_KEY = "logo";
	public static final String LARGE_IMAGE_TEXT = "MR_CRIP Client";

	private static final Logger LOGGER = LoggerFactory.getLogger("mr_crip_client");
	private static final int OP_HANDSHAKE = 0;
	private static final int OP_FRAME = 1;
	private static final int MAX_FRAME_LENGTH = 1024 * 1024;
	private static final int MAX_PIPES = 10;
	private static final boolean IS_WINDOWS = System.getProperty("os.name", "")
			.toLowerCase(Locale.ROOT)
			.contains("win");

	private final long sessionStartEpochSeconds = Instant.now().getEpochSecond();
	private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "MR_CRIP-Discord-IPC");
		thread.setDaemon(true);
		return thread;
	});

	private IpcTransport transport;
	private volatile boolean closed;
	private boolean loggedMissingClientId;
	private boolean loggedUnavailable;

	public void updateActivity(String details, String state) {
		if (closed) {
			return;
		}
		executor.execute(() -> doUpdateActivity(details, state));
	}

	public void clearActivity() {
		if (closed) {
			return;
		}
		executor.execute(this::doClearActivity);
	}

	public void shutdown() {
		if (closed) {
			return;
		}
		closed = true;
		executor.execute(() -> {
			doClearActivity();
			closeTransport();
		});
		executor.shutdown();
	}

	private void doUpdateActivity(String details, String state) {
		if (!hasValidClientId()) {
			if (!loggedMissingClientId) {
				loggedMissingClientId = true;
				LOGGER.info("Discord RPC CLIENT_ID is not configured; skipping Discord IPC connection");
			}
			return;
		}

		if (!ensureConnected()) {
			return;
		}

		try {
			String activityJson = buildActivityJson(details, state);
			sendSetActivity(activityJson);
		} catch (IOException e) {
			handleIoFailure("Failed to update Discord activity", e);
		}
	}

	private void doClearActivity() {
		if (transport == null) {
			return;
		}
		try {
			sendSetActivity("null");
		} catch (IOException e) {
			handleIoFailure("Failed to clear Discord activity", e);
		} finally {
			closeTransport();
		}
	}

	private boolean hasValidClientId() {
		return CLIENT_ID != null && !CLIENT_ID.isBlank() && !CLIENT_ID.equals("YOUR_DISCORD_CLIENT_ID");
	}

	private boolean ensureConnected() {
		if (transport != null) {
			return true;
		}

		IpcTransport connected = openAvailablePipe();
		if (connected == null) {
			if (!loggedUnavailable) {
				loggedUnavailable = true;
				LOGGER.info("Discord IPC is unavailable (is Discord running?); will retry on next presence event");
			}
			return false;
		}

		transport = connected;
		try {
			String handshake = "{\"v\":1,\"client_id\":" + jsonString(CLIENT_ID) + "}";
			sendFrame(OP_HANDSHAKE, handshake);
			readFrame();
			loggedUnavailable = false;
			LOGGER.debug("Connected to Discord IPC");
			return true;
		} catch (IOException e) {
			handleIoFailure("Discord IPC handshake failed", e);
			return false;
		}
	}

	private void sendSetActivity(String activityJson) throws IOException {
		long pid = ProcessHandle.current().pid();
		String nonce = UUID.randomUUID().toString();
		String payload = "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":" + pid
				+ ",\"activity\":" + activityJson
				+ "},\"nonce\":" + jsonString(nonce) + "}";
		sendFrame(OP_FRAME, payload);
		readFrame();
	}

	private String buildActivityJson(String details, String state) {
		StringBuilder json = new StringBuilder();
		json.append('{');
		if (details != null && !details.isBlank()) {
			json.append("\"details\":").append(jsonString(details)).append(',');
		}
		if (state != null && !state.isBlank()) {
			json.append("\"state\":").append(jsonString(state)).append(',');
		}
		json.append("\"assets\":{\"large_image\":").append(jsonString(LARGE_IMAGE_KEY))
				.append(",\"large_text\":").append(jsonString(LARGE_IMAGE_TEXT))
				.append("},");
		json.append("\"timestamps\":{\"start\":").append(sessionStartEpochSeconds).append("}}");
		return json.toString();
	}

	private void sendFrame(int opcode, String json) throws IOException {
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		ByteBuffer buffer = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
		buffer.putInt(opcode);
		buffer.putInt(body.length);
		buffer.put(body);
		transport.writeFully(buffer.array());
	}

	private String readFrame() throws IOException {
		byte[] header = new byte[8];
		transport.readFully(header);
		ByteBuffer headerBuffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
		headerBuffer.getInt(); // opcode
		int length = headerBuffer.getInt();
		if (length < 0 || length > MAX_FRAME_LENGTH) {
			throw new IOException("Invalid Discord IPC frame length: " + length);
		}
		byte[] body = new byte[length];
		transport.readFully(body);
		return new String(body, StandardCharsets.UTF_8);
	}

	private void handleIoFailure(String message, IOException e) {
		closeTransport();
		if (!loggedUnavailable) {
			loggedUnavailable = true;
			LOGGER.debug("{}: {}", message, e.getMessage());
		}
	}

	private void closeTransport() {
		if (transport != null) {
			try {
				transport.close();
			} catch (IOException ignored) {
				// Nothing actionable when closing a broken IPC pipe.
			} finally {
				transport = null;
			}
		}
	}

	private static IpcTransport openAvailablePipe() {
		if (IS_WINDOWS) {
			for (int i = 0; i < MAX_PIPES; i++) {
				String pipeName = "\\\\.\\pipe\\discord-ipc-" + i;
				try {
					return new WindowsPipeTransport(new RandomAccessFile(pipeName, "rw"));
				} catch (IOException ignored) {
					// Try next pipe index.
				}
			}
			return null;
		}

		for (Path dir : getUnixTempDirs()) {
			for (int i = 0; i < MAX_PIPES; i++) {
				Path socketPath = dir.resolve("discord-ipc-" + i);
				if (!Files.exists(socketPath)) {
					continue;
				}
				try {
					SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
					channel.connect(UnixDomainSocketAddress.of(socketPath));
					return new UnixSocketTransport(channel);
				} catch (IOException ignored) {
					// Try next socket path.
				}
			}
		}
		return null;
	}

	private static List<Path> getUnixTempDirs() {
		List<Path> dirs = new ArrayList<>();
		for (String env : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
			String value = System.getenv(env);
			if (value != null && !value.isBlank()) {
				dirs.add(Path.of(value));
			}
		}
		dirs.add(Path.of("/tmp"));
		return dirs;
	}

	private static String jsonString(String value) {
		StringBuilder escaped = new StringBuilder(value.length() + 2);
		escaped.append('"');
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
				case '"' -> escaped.append("\\\"");
				case '\\' -> escaped.append("\\\\");
				case '\b' -> escaped.append("\\b");
				case '\f' -> escaped.append("\\f");
				case '\n' -> escaped.append("\\n");
				case '\r' -> escaped.append("\\r");
				case '\t' -> escaped.append("\\t");
				default -> {
					if (c < 0x20) {
						escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
					} else {
						escaped.append(c);
					}
				}
			}
		}
		escaped.append('"');
		return escaped.toString();
	}

	private interface IpcTransport extends Closeable {
		void writeFully(byte[] data) throws IOException;

		void readFully(byte[] data) throws IOException;
	}

	private static final class WindowsPipeTransport implements IpcTransport {
		private final RandomAccessFile pipe;

		WindowsPipeTransport(RandomAccessFile pipe) {
			this.pipe = pipe;
		}

		@Override
		public void writeFully(byte[] data) throws IOException {
			pipe.write(data);
		}

		@Override
		public void readFully(byte[] data) throws IOException {
			pipe.readFully(data);
		}

		@Override
		public void close() throws IOException {
			pipe.close();
		}
	}

	private static final class UnixSocketTransport implements IpcTransport {
		private final SocketChannel channel;

		UnixSocketTransport(SocketChannel channel) {
			this.channel = channel;
		}

		@Override
		public void writeFully(byte[] data) throws IOException {
			ByteBuffer buffer = ByteBuffer.wrap(data);
			while (buffer.hasRemaining()) {
				channel.write(buffer);
			}
		}

		@Override
		public void readFully(byte[] data) throws IOException {
			ByteBuffer buffer = ByteBuffer.wrap(data);
			while (buffer.hasRemaining()) {
				int read = channel.read(buffer);
				if (read < 0) {
					throw new EOFException("Discord IPC socket closed");
				}
			}
		}

		@Override
		public void close() throws IOException {
			channel.close();
		}
	}
}
