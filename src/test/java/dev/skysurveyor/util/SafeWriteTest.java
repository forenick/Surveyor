package dev.skysurveyor.util;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SafeWriteTest {
	@Test
	void aDriveThatCantFlushStillCountsAsWritten() throws IOException {
		NoFlush channel = new NoFlush();
		SafeWrite.write(channel, "{\"a\":1}\n");
		assertEquals("{\"a\":1}\n", channel.text.toString(), "a throw here would write the line again");
	}

	private static final class NoFlush extends FileChannel {
		final StringBuilder text = new StringBuilder();

		@Override
		public int write(ByteBuffer from) {
			int size = from.remaining();
			text.append(StandardCharsets.UTF_8.decode(from));
			return size;
		}

		@Override
		public void force(boolean metaData) throws IOException {
			throw new IOException("not supported");
		}

		@Override
		public int read(ByteBuffer to) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long read(ByteBuffer[] to, int offset, int length) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long write(ByteBuffer[] from, int offset, int length) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long position() {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileChannel position(long at) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long size() {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileChannel truncate(long size) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long transferTo(long position, long count, WritableByteChannel to) {
			throw new UnsupportedOperationException();
		}

		@Override
		public long transferFrom(ReadableByteChannel from, long position, long count) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int read(ByteBuffer to, long position) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int write(ByteBuffer from, long position) {
			throw new UnsupportedOperationException();
		}

		@Override
		public MappedByteBuffer map(MapMode mode, long position, long size) {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileLock lock(long position, long size, boolean shared) {
			throw new UnsupportedOperationException();
		}

		@Override
		public FileLock tryLock(long position, long size, boolean shared) {
			throw new UnsupportedOperationException();
		}

		@Override
		protected void implCloseChannel() {
		}
	}
}
