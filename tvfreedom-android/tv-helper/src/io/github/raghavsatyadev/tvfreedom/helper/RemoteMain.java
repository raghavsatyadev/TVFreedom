package io.github.raghavsatyadev.tvfreedom.helper;

import android.hardware.input.InputManager;
import android.os.SystemClock;
import android.util.Base64;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * Transient persistent Remote session helper run via app_process from /data/local/tmp.
 * Injects low-latency key/text events via InputManager and optional /dev/uhid mouse + gamepad.
 * Exits and tears down all virtual HID devices immediately when stdin closes or QUIT arrives.
 */
public final class RemoteMain {
    private static Object inputManager;
    private static Method injectMethod;
    private static UhidDevice mouse;
    private static UhidDevice gamepad;

    public static void main(String[] args) {
        initInputManager();
        System.out.println("READY");
        System.out.flush();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if ("QUIT".equals(line)) break;
                handle(line);
            }
        } catch (Throwable ignored) {
        } finally {
            closeHid();
        }
    }

    private static void handle(String line) {
        try {
            String[] p = line.split(" ");
            switch (p[0]) {
                case "KEY":
                    if (p.length >= 2) sendKey(Integer.parseInt(p[1]));
                    break;
                case "KEYDOWN":
                    if (p.length >= 2) injectKey(KeyEvent.ACTION_DOWN, Integer.parseInt(p[1]));
                    break;
                case "KEYUP":
                    if (p.length >= 2) injectKey(KeyEvent.ACTION_UP, Integer.parseInt(p[1]));
                    break;
                case "TEXT":
                    if (p.length >= 2) sendText(new String(Base64.decode(p[1], Base64.DEFAULT), StandardCharsets.UTF_8));
                    break;
                case "MOUSE_INIT":
                    initMouse();
                    break;
                case "M":
                    if (mouse != null && p.length >= 5) {
                        mouse.sendMouse(
                            Integer.parseInt(p[1]),
                            Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]),
                            Integer.parseInt(p[4])
                        );
                    }
                    break;
                case "PAD_INIT":
                    initGamepad();
                    break;
                case "P":
                    if (gamepad != null && p.length >= 5) {
                        gamepad.sendGamepad(
                            Integer.parseInt(p[1]),
                            Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]),
                            Integer.parseInt(p[4])
                        );
                    }
                    break;
                case "CLOSE_HID":
                    closeHid();
                    break;
                default:
                    break;
            }
        } catch (Throwable t) {
            System.out.println("ERR " + t.getMessage());
            System.out.flush();
        }
    }

    private static void initMouse() {
        closeMouse();
        try {
            mouse = UhidDevice.createMouse();
            System.out.println("OK MOUSE");
        } catch (Throwable t) {
            System.out.println("ERR MOUSE " + t.getMessage());
        }
        System.out.flush();
    }

    private static void initGamepad() {
        closeGamepad();
        try {
            gamepad = UhidDevice.createGamepad();
            System.out.println("OK PAD");
        } catch (Throwable t) {
            System.out.println("ERR PAD " + t.getMessage());
        }
        System.out.flush();
    }

    private static void closeMouse() {
        if (mouse != null) { mouse.close(); mouse = null; }
    }

    private static void closeGamepad() {
        if (gamepad != null) { gamepad.close(); gamepad = null; }
    }

    private static void closeHid() {
        closeMouse();
        closeGamepad();
    }

    private static void initInputManager() {
        try {
            // Android 14+ uses InputManagerGlobal; older Android uses InputManager.getInstance().
            Class<?> cls;
            try {
                cls = Class.forName("android.hardware.input.InputManagerGlobal");
            } catch (ClassNotFoundException e) {
                cls = InputManager.class;
            }
            Method getInstance = cls.getMethod("getInstance");
            inputManager = getInstance.invoke(null);
            injectMethod = cls.getMethod("injectInputEvent", InputEvent.class, int.class);
        } catch (Throwable ignored) {
        }
    }

    private static void sendKey(int keyCode) {
        injectKey(KeyEvent.ACTION_DOWN, keyCode);
        injectKey(KeyEvent.ACTION_UP, keyCode);
    }

    private static void injectKey(int action, int keyCode) {
        if (inputManager == null || injectMethod == null) return;
        try {
            long now = SystemClock.uptimeMillis();
            KeyEvent ev = new KeyEvent(now, now, action, keyCode, 0, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD);
            injectMethod.invoke(inputManager, ev, 0);
        } catch (Throwable ignored) {
        }
    }

    private static void sendText(String text) {
        if (inputManager == null || injectMethod == null || text.isEmpty()) return;
        try {
            KeyCharacterMap kcm = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD);
            KeyEvent[] events = kcm.getEvents(text.toCharArray());
            if (events != null) {
                for (KeyEvent ev : events) {
                    injectMethod.invoke(inputManager, ev, 0);
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
