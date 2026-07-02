package com.vulkania.engine;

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

    public void cleanup() {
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
