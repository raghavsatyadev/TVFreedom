package io.github.raghavsatyadev.tvfreedom.helper;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/**
 * Pure-Java Linux /dev/uhid virtual HID driver (Android 10+, shell uid 2000).
 * Opens /dev/uhid read-write, drains kernel output events on a daemon thread so writes never stall,
 * and destroys the virtual mouse or classic gamepad cleanly on close.
 */
final class UhidDevice implements Closeable {
    private static final int UHID_DESTROY = 1;
    private static final int UHID_CREATE2 = 11;
    private static final int UHID_INPUT2 = 12;
    private static final short BUS_VIRTUAL = 0x06;
    private static final int UHID_EVENT_SIZE = 4380;

    // Standard 4-byte HID mouse: buttons (3 bits + 5 pad), rel X, rel Y, vertical wheel.
    static final byte[] MOUSE_DESCRIPTOR = new byte[] {
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x02,       // Usage (Mouse)
        (byte) 0xA1, 0x01,// Collection (Application)
        0x09, 0x01,       //   Usage (Pointer)
        (byte) 0xA1, 0x00,//   Collection (Physical)
        0x05, 0x09,       //     Usage Page (Button)
        0x19, 0x01,       //     Usage Minimum (1)
        0x29, 0x03,       //     Usage Maximum (3)
        0x15, 0x00,       //     Logical Minimum (0)
        0x25, 0x01,       //     Logical Maximum (1)
        (byte) 0x95, 0x03,//     Report Count (3)
        0x75, 0x01,       //     Report Size (1)
        (byte) 0x81, 0x02,//     Input (Data, Variable, Absolute)
        (byte) 0x95, 0x01,//     Report Count (1)
        0x75, 0x05,       //     Report Size (5)
        (byte) 0x81, 0x01,//     Input (Constant)
        0x05, 0x01,       //     Usage Page (Generic Desktop)
        0x09, 0x30,       //     Usage (X)
        0x09, 0x31,       //     Usage (Y)
        0x09, 0x38,       //     Usage (Wheel)
        0x15, (byte) 0x81,//     Logical Minimum (-127)
        0x25, 0x7F,       //     Logical Maximum (127)
        0x75, 0x08,       //     Report Size (8)
        (byte) 0x95, 0x03,//     Report Count (3)
        (byte) 0x81, 0x06,//     Input (Data, Variable, Relative)
        (byte) 0xC0,      //   End Collection
        (byte) 0xC0       // End Collection
    };

    // Standard 5-byte HID gamepad: 16 buttons (2 bytes) + 8-way hat switch (1 byte) + X/Y stick (2 bytes).
    static final byte[] GAMEPAD_DESCRIPTOR = new byte[] {
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x05,       // Usage (Game Pad)
        (byte) 0xA1, 0x01,// Collection (Application)
        0x05, 0x09,       //   Usage Page (Button)
        0x19, 0x01,       //   Usage Minimum (1)
        0x29, 0x10,       //   Usage Maximum (16)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x01,       //   Logical Maximum (1)
        (byte) 0x95, 0x10,//   Report Count (16)
        0x75, 0x01,       //   Report Size (1)
        (byte) 0x81, 0x02,//   Input (Data, Variable, Absolute)
        0x05, 0x01,       //   Usage Page (Generic Desktop)
        0x09, 0x39,       //   Usage (Hat switch)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x07,       //   Logical Maximum (7)
        0x35, 0x00,       //   Physical Minimum (0)
        0x46, 0x3B, 0x01, //   Physical Maximum (315)
        0x65, 0x14,       //   Unit (Degrees)
        0x75, 0x04,       //   Report Size (4)
        (byte) 0x95, 0x01,//   Report Count (1)
        (byte) 0x81, 0x42,//   Input (Data, Variable, Absolute, Null State)
        0x75, 0x04,       //   Report Size (4)
        (byte) 0x95, 0x01,//   Report Count (1)
        (byte) 0x81, 0x01,//   Input (Constant)
        0x09, 0x30,       //   Usage (X)
        0x09, 0x31,       //   Usage (Y)
        0x15, (byte) 0x81,//   Logical Minimum (-127)
        0x25, 0x7F,       //   Logical Maximum (127)
        0x75, 0x08,       //   Report Size (8)
        (byte) 0x95, 0x02,//   Report Count (2)
        (byte) 0x81, 0x02,//   Input (Data, Variable, Absolute)
        (byte) 0xC0       // End Collection
    };

    private final RandomAccessFile dev;
    private final Object writeLock = new Object();
    private volatile boolean closed = false;

    private UhidDevice(String name, String uniq, int productId, byte[] descriptor) throws IOException {
        this.dev = new RandomAccessFile("/dev/uhid", "rw");
        ByteBuffer buf = ByteBuffer.allocate(UHID_EVENT_SIZE).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(0, UHID_CREATE2);
        putFixedString(buf, 4, 128, name);
        putFixedString(buf, 132, 64, "tvfreedom/uhid");
        putFixedString(buf, 196, 64, uniq);
        buf.putShort(260, (short) descriptor.length);
        buf.putShort(262, BUS_VIRTUAL);
        buf.putInt(264, 0x18D1);
        buf.putInt(268, productId);
        buf.putInt(272, 1);
        buf.putInt(276, 0);
        buf.position(280);
        buf.put(descriptor);
        synchronized (writeLock) {
            dev.write(buf.array(), 0, UHID_EVENT_SIZE);
        }
        startEventDrain(uniq);
    }

    /** Drain kernel UHID_START / UHID_OPEN / UHID_OUTPUT events in the background. */
    private void startEventDrain(String tag) {
        Thread t = new Thread(() -> {
            byte[] sink = new byte[UHID_EVENT_SIZE];
            while (!closed) {
                try {
                    if (dev.read(sink) < 0) break;
                } catch (Throwable ignored) {
                    break;
                }
            }
        }, "uhid-drain-" + tag);
        t.setDaemon(true);
        t.start();
    }

    static UhidDevice createMouse() throws IOException {
        return new UhidDevice("TVFreedom Mouse", "tvf-mouse-1", 0x4F01, MOUSE_DESCRIPTOR);
    }

    static UhidDevice createGamepad() throws IOException {
        return new UhidDevice("TVFreedom Gamepad", "tvf-pad-1", 0x4F02, GAMEPAD_DESCRIPTOR);
    }

    void sendReport(byte[] report) throws IOException {
        if (closed) return;
        ByteBuffer buf = ByteBuffer.allocate(6 + report.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(0, UHID_INPUT2);
        buf.putShort(4, (short) report.length);
        buf.position(6);
        buf.put(report);
        synchronized (writeLock) {
            if (!closed) dev.write(buf.array());
        }
    }

    void sendMouse(int buttons, int dx, int dy, int wheel) throws IOException {
        sendReport(new byte[] {
            (byte) (buttons & 0x07),
            clampByte(dx),
            clampByte(dy),
            clampByte(wheel),
        });
    }

    void sendGamepad(int buttonMask, int hat, int lx, int ly) throws IOException {
        sendReport(new byte[] {
            (byte) (buttonMask & 0xFF),
            (byte) ((buttonMask >> 8) & 0xFF),
            (byte) (hat & 0x0F),
            clampByte(lx),
            clampByte(ly),
        });
    }

    private static byte clampByte(int v) {
        if (v < -127) return -127;
        if (v > 127) return 127;
        return (byte) v;
    }

    private static void putFixedString(ByteBuffer buf, int offset, int maxLen, String s) {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        int len = Math.min(bytes.length, maxLen - 1);
        for (int i = 0; i < len; i++) buf.put(offset + i, bytes[i]);
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        synchronized (writeLock) {
            try {
                ByteBuffer buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
                buf.putInt(0, UHID_DESTROY);
                dev.write(buf.array());
            } catch (Throwable ignored) {
            } finally {
                try { dev.close(); } catch (Throwable ignored) {}
            }
        }
    }
}
