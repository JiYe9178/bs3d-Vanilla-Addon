package dev.kizuna.bs3d.vanilla.smoke;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * 往本次验收的 Xvfb 显示器里注入真实的鼠标移动、按键和键盘事件（XTest）。
 * 事件走 X 服务器 → GLFW 回调 → 原版 MouseHandler/KeyboardHandler → Fabric 屏幕事件 → 屏幕，
 * 和玩家真按一样经过每一层；不碰用户桌面（只连 DISPLAY 指向的那个 Xvfb）。
 */
final class XInput {
    static final int LEFT = 1;
    static final int MIDDLE = 2;
    static final int RIGHT = 3;
    static final int WHEEL_UP = 4;
    static final int WHEEL_DOWN = 5;
    static final int SHIFT = 0xffe1;
    static final int CONTROL = 0xffe3;
    static final int ESCAPE = 0xff1b;

    private static final String SCRIPT = """
            import ctypes, sys
            x11 = ctypes.CDLL("libX11.so.6")
            xtest = ctypes.CDLL("libXtst.so.6")
            x11.XOpenDisplay.restype = ctypes.c_void_p
            x11.XKeysymToKeycode.argtypes = [ctypes.c_void_p, ctypes.c_ulong]
            x11.XKeysymToKeycode.restype = ctypes.c_uint
            x11.XFlush.argtypes = [ctypes.c_void_p]
            xtest.XTestFakeKeyEvent.argtypes = [ctypes.c_void_p, ctypes.c_uint, ctypes.c_int, ctypes.c_ulong]
            xtest.XTestFakeButtonEvent.argtypes = [ctypes.c_void_p, ctypes.c_uint, ctypes.c_int, ctypes.c_ulong]
            xtest.XTestFakeMotionEvent.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_int, ctypes.c_int, ctypes.c_ulong]
            display = x11.XOpenDisplay(None)
            if not display:
                raise RuntimeError("Xvfb DISPLAY unavailable")
            for line in sys.stdin:
                kind, a, b = line.split()
                if kind == "m":
                    xtest.XTestFakeMotionEvent(display, -1, int(a), int(b), 0)
                elif kind == "b":
                    xtest.XTestFakeButtonEvent(display, int(a), int(b), 0)
                else:
                    xtest.XTestFakeKeyEvent(display, x11.XKeysymToKeycode(display, int(a)), int(b), 0)
                x11.XFlush(display)
                print("ok", flush=True)
            """;

    private final Process process;
    private final Writer input;
    private final BufferedReader output;

    XInput() {
        try {
            process = new ProcessBuilder("python3", "-u", "-c", SCRIPT)
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        input = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
        output = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
    }

    /** 指针移到显示器上的绝对像素。 */
    void move(int x, int y) {
        send("m " + x + " " + y);
    }

    void button(int button, boolean down) {
        send("b " + button + " " + (down ? 1 : 0));
    }

    void key(int keysym, boolean down) {
        send("k " + keysym + " " + (down ? 1 : 0));
    }

    void tap(int keysym) {
        key(keysym, true);
        key(keysym, false);
    }

    void click(int button) {
        button(button, true);
        button(button, false);
    }

    private void send(String line) {
        // 每条等 X 服务器收下再返回，事件顺序和调用顺序一致。
        try {
            input.write(line + "\n");
            input.flush();
            String reply = output.readLine();
            if (!"ok".equals(reply)) {
                throw new IllegalStateException("XTest 注入失败：" + line + " → " + reply);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
