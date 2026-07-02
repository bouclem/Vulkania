package com.vulkania.engine;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkFenceCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;

import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.VK10.*;

public class FrameData {

    private static final int MAX_FRAMES_IN_FLIGHT = 2;

    private final VulkanContext ctx;
    private VkCommandBuffer[] commandBuffers;
    private long[] imageAvailableSemaphores;
    private long[] renderFinishedSemaphores;
    private long[] inFlightFences;
    private int currentFrame;

    public FrameData(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void init() {
        createCommandBuffers();
        createSyncObjects();
    }

    private void createCommandBuffers() {
        try (MemoryStack stack = stackPush()) {
            VkCommandBufferAllocateInfo allocInfo = VkCommandBufferAllocateInfo.calloc(stack)
                    .sType$Default()
                    .commandPool(ctx.getCommandPool())
                    .level(VK_COMMAND_BUFFER_LEVEL_PRIMARY)
                    .commandBufferCount(MAX_FRAMES_IN_FLIGHT);

            PointerBuffer pCommandBuffers = stack.mallocPointer(MAX_FRAMES_IN_FLIGHT);
            int err = vkAllocateCommandBuffers(ctx.getDevice(), allocInfo, pCommandBuffers);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to allocate command buffers: " + err);
            }

            commandBuffers = new VkCommandBuffer[MAX_FRAMES_IN_FLIGHT];
            for (int i = 0; i < MAX_FRAMES_IN_FLIGHT; i++) {
                commandBuffers[i] = new VkCommandBuffer(pCommandBuffers.get(i), ctx.getDevice());
            }
        }
    }

    private void createSyncObjects() {
        imageAvailableSemaphores = new long[MAX_FRAMES_IN_FLIGHT];
        renderFinishedSemaphores = new long[MAX_FRAMES_IN_FLIGHT];
        inFlightFences = new long[MAX_FRAMES_IN_FLIGHT];

        try (MemoryStack stack = stackPush()) {
            VkSemaphoreCreateInfo semaphoreInfo = VkSemaphoreCreateInfo.calloc(stack)
                    .sType$Default();

            VkFenceCreateInfo fenceInfo = VkFenceCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK_FENCE_CREATE_SIGNALED_BIT);

            LongBuffer pSemaphore = stack.mallocLong(1);
            LongBuffer pFence = stack.mallocLong(1);

            for (int i = 0; i < MAX_FRAMES_IN_FLIGHT; i++) {
                int err = vkCreateSemaphore(ctx.getDevice(), semaphoreInfo, null, pSemaphore);
                if (err != VK_SUCCESS) {
                    throw new RuntimeException("Failed to create semaphore: " + err);
                }
                imageAvailableSemaphores[i] = pSemaphore.get(0);

                err = vkCreateSemaphore(ctx.getDevice(), semaphoreInfo, null, pSemaphore);
                if (err != VK_SUCCESS) {
                    throw new RuntimeException("Failed to create semaphore: " + err);
                }
                renderFinishedSemaphores[i] = pSemaphore.get(0);

                err = vkCreateFence(ctx.getDevice(), fenceInfo, null, pFence);
                if (err != VK_SUCCESS) {
                    throw new RuntimeException("Failed to create fence: " + err);
                }
                inFlightFences[i] = pFence.get(0);
            }
        }
    }

    public VkCommandBuffer getCommandBuffer() {
        return commandBuffers[currentFrame];
    }

    public long getImageAvailableSemaphore() {
        return imageAvailableSemaphores[currentFrame];
    }

    public long getRenderFinishedSemaphore() {
        return renderFinishedSemaphores[currentFrame];
    }

    public long getInFlightFence() {
        return inFlightFences[currentFrame];
    }

    public int getCurrentFrame() {
        return currentFrame;
    }

    public void advanceFrame() {
        currentFrame = (currentFrame + 1) % MAX_FRAMES_IN_FLIGHT;
    }

    public static int getMaxFramesInFlight() {
        return MAX_FRAMES_IN_FLIGHT;
    }

    public void cleanup() {
        for (int i = 0; i < MAX_FRAMES_IN_FLIGHT; i++) {
            if (imageAvailableSemaphores[i] != 0) {
                vkDestroySemaphore(ctx.getDevice(), imageAvailableSemaphores[i], null);
            }
            if (renderFinishedSemaphores[i] != 0) {
                vkDestroySemaphore(ctx.getDevice(), renderFinishedSemaphores[i], null);
            }
            if (inFlightFences[i] != 0) {
                vkDestroyFence(ctx.getDevice(), inFlightFences[i], null);
            }
        }
    }
}
