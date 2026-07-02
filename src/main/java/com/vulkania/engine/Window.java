package com.vulkania.engine;

import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.glfw.GLFWWindowSizeCallback;
import org.lwjgl.system.MemoryUtil;

import static org.lwjgl.glfw.GLFW.*;

public class Window {

    private long windowHandle;
    private String title;
    private int width;
    private int height;
    private boolean resized;
    private boolean shouldClose;

    private GLFWErrorCallback errorCallback;
    private GLFWWindowSizeCallback sizeCallback;
    private GLFWCursorPosCallback cursorPosCallback;

    private double mouseX;
    private double mouseY;
    private boolean mouseMoved;

    public Window(String title, int width, int height) {
        this.title = title;
        this.width = width;
        this.height = height;
        this.resized = false;
        this.shouldClose = false;
    }

    public void init() {
        errorCallback = GLFWErrorCallback.createPrint(System.err);
        glfwSetErrorCallback(errorCallback);

        if (!glfwInit()) {
            throw new RuntimeException("Failed to initialize GLFW");
        }

        glfwWindowHint(GLFW_CLIENT_API, GLFW_NO_API);
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);

        windowHandle = glfwCreateWindow(width, height, title, MemoryUtil.NULL, MemoryUtil.NULL);
        if (windowHandle == MemoryUtil.NULL) {
            throw new RuntimeException("Failed to create GLFW window");
        }

        glfwSetWindowSizeCallback(windowHandle, sizeCallback = new GLFWWindowSizeCallback() {
            @Override
            public void invoke(long window, int w, int h) {
                if (w > 0 && h > 0) {
                    width = w;
                    height = h;
                    resized = true;
                }
            }
        });

        GLFWVidMode vidMode = glfwGetVideoMode(glfwGetPrimaryMonitor());
        if (vidMode != null) {
            glfwSetWindowPos(windowHandle,
                    (vidMode.width() - width) / 2,
                    (vidMode.height() - height) / 2);
        }

        glfwShowWindow(windowHandle);

        glfwSetInputMode(windowHandle, GLFW_CURSOR, GLFW_CURSOR_DISABLED);

        glfwSetCursorPosCallback(windowHandle, cursorPosCallback = new GLFWCursorPosCallback() {
            @Override
            public void invoke(long window, double xpos, double ypos) {
                mouseX = xpos;
                mouseY = ypos;
                mouseMoved = true;
            }
        });
    }

    public void pollEvents() {
        glfwPollEvents();
        shouldClose = glfwWindowShouldClose(windowHandle);
    }

    public boolean shouldClose() {
        return shouldClose;
    }

    public boolean wasResized() {
        boolean result = resized;
        resized = false;
        return result;
    }

    public long getHandle() {
        return windowHandle;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        glfwSetWindowTitle(windowHandle, title);
    }

    public boolean isKeyPressed(int key) {
        return glfwGetKey(windowHandle, key) == GLFW_PRESS;
    }

    public double getMouseX() { return mouseX; }
    public double getMouseY() { return mouseY; }

    public boolean wasMouseMoved() {
        boolean result = mouseMoved;
        mouseMoved = false;
        return result;
    }

    public void cleanup() {
        if (cursorPosCallback != null) {
            cursorPosCallback.free();
        }
        if (sizeCallback != null) {
            sizeCallback.free();
        }
        if (windowHandle != 0) {
            glfwDestroyWindow(windowHandle);
        }
        glfwTerminate();
        if (errorCallback != null) {
            errorCallback.free();
        }
    }
}
