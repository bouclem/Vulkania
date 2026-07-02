package com.vulkania;

import com.vulkania.engine.Camera;
import com.vulkania.engine.VulkanContext;
import com.vulkania.engine.Window;
import com.vulkania.renderer.VulkanRenderer;

public class Vulkania {

    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final String TITLE = "Vulkania - Vulkan Minecraft Clone";

    private Window window;
    private VulkanContext vulkanContext;
    private VulkanRenderer renderer;
    private Camera camera;

    private boolean running = false;
    private int fps = 0;
    private int frameCount = 0;
    private long lastFpsTime = 0;
    private long lastFrameTime = 0;

    public void run() {
        init();
        loop();
        cleanup();
    }

    private void init() {
        window = new Window(TITLE, WIDTH, HEIGHT);
        window.init();

        vulkanContext = new VulkanContext();
        vulkanContext.init(window);

        renderer = new VulkanRenderer(vulkanContext);
        renderer.init(window);
        camera = renderer.getCamera();

        lastFpsTime = System.currentTimeMillis();
        lastFrameTime = System.nanoTime();
    }

    private void loop() {
        running = true;

        while (running) {
            window.pollEvents();

            if (window.shouldClose()) {
                running = false;
                break;
            }

            if (window.wasResized()) {
                renderer.onResize(window.getWidth(), window.getHeight());
            }

            long now = System.nanoTime();
            float dt = (now - lastFrameTime) / 1_000_000_000.0f;
            lastFrameTime = now;

            update(dt);
            render();

            updateFps();
        }

        vkDeviceWaitIdle();
    }

    private void update(float dt) {
        if (window.wasMouseMoved()) {
            camera.processMouse(window.getMouseX(), window.getMouseY());
        }
        camera.processKeyboard(window, dt);
    }

    private void render() {
        renderer.renderFrame();
    }

    private void updateFps() {
        frameCount++;
        long now = System.currentTimeMillis();
        if (now - lastFpsTime >= 1000) {
            fps = frameCount;
            frameCount = 0;
            lastFpsTime = now;
            window.setTitle(TITLE + " - FPS: " + fps);
        }
    }

    private void vkDeviceWaitIdle() {
        org.lwjgl.vulkan.VK10.vkDeviceWaitIdle(vulkanContext.getDevice());
    }

    private void cleanup() {
        renderer.cleanup();
        vulkanContext.cleanup();
        window.cleanup();
    }

    public static void main(String[] args) {
        new Vulkania().run();
    }
}
