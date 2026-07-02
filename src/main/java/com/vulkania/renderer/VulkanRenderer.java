package com.vulkania.renderer;

import com.vulkania.engine.*;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.IntBuffer;
import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.vulkan.VK10.*;

public class VulkanRenderer {

    private final VulkanContext ctx;
    private Swapchain swapchain;
    private Pipeline pipeline;
    private FrameData frameData;
    private boolean framebufferResized;

    public VulkanRenderer(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void init(Window window) {
        swapchain = new Swapchain(ctx);
        swapchain.create(window.getWidth(), window.getHeight());

        pipeline = new Pipeline(ctx);
        pipeline.create(swapchain);

        frameData = new FrameData(ctx);
        frameData.init();
    }

    public void markFramebufferResized() {
        framebufferResized = true;
    }

    public void renderFrame() {
        try (MemoryStack stack = stackPush()) {
            vkWaitForFences(ctx.getDevice(), frameData.getInFlightFence(), true, Long.MAX_VALUE);

            IntBuffer pImageIndex = stack.ints(0);
            int result = vkAcquireNextImageKHR(ctx.getDevice(), swapchain.getSwapchain(),
                    Long.MAX_VALUE, frameData.getImageAvailableSemaphore(), 0, pImageIndex);

            if (result == VK_ERROR_OUT_OF_DATE_KHR) {
                recreateSwapchain();
                return;
            } else if (result != VK_SUCCESS && result != VK_SUBOPTIMAL_KHR) {
                throw new RuntimeException("Failed to acquire swapchain image: " + result);
            }

            int imageIndex = pImageIndex.get(0);

            vkResetFences(ctx.getDevice(), frameData.getInFlightFence());

            VkCommandBuffer commandBuffer = frameData.getCommandBuffer();
            vkResetCommandBuffer(commandBuffer, 0);

            recordCommandBuffer(commandBuffer, imageIndex);

            VkSubmitInfo submitInfo = VkSubmitInfo.calloc(stack)
                    .sType$Default()
                    .pWaitSemaphores(stack.longs(frameData.getImageAvailableSemaphore()))
                    .pWaitDstStageMask(stack.ints(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT))
                    .pCommandBuffers(stack.pointers(commandBuffer))
                    .pSignalSemaphores(stack.longs(frameData.getRenderFinishedSemaphore()));

            result = vkQueueSubmit(ctx.getGraphicsQueue(), submitInfo, frameData.getInFlightFence());
            if (result != VK_SUCCESS) {
                throw new RuntimeException("Failed to submit draw command buffer: " + result);
            }

            VkPresentInfoKHR presentInfo = VkPresentInfoKHR.calloc(stack)
                    .sType$Default()
                    .pWaitSemaphores(stack.longs(frameData.getRenderFinishedSemaphore()))
                    .pSwapchains(stack.longs(swapchain.getSwapchain()))
                    .pImageIndices(pImageIndex);

            result = vkQueuePresentKHR(ctx.getPresentQueue(), presentInfo);

            if (result == VK_ERROR_OUT_OF_DATE_KHR || result == VK_SUBOPTIMAL_KHR || framebufferResized) {
                framebufferResized = false;
                recreateSwapchain();
            } else if (result != VK_SUCCESS) {
                throw new RuntimeException("Failed to present swapchain image: " + result);
            }

            frameData.advanceFrame();
        }
    }

    private void recordCommandBuffer(VkCommandBuffer commandBuffer, int imageIndex) {
        try (MemoryStack stack = stackPush()) {
            VkCommandBufferBeginInfo beginInfo = VkCommandBufferBeginInfo.calloc(stack)
                    .sType$Default();

            int err = vkBeginCommandBuffer(commandBuffer, beginInfo);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to begin recording command buffer: " + err);
            }

            VkRenderPassBeginInfo renderPassInfo = VkRenderPassBeginInfo.calloc(stack)
                    .sType$Default()
                    .renderPass(pipeline.getRenderPass())
                    .framebuffer(pipeline.getFramebuffers()[imageIndex])
                    .renderArea(it -> it
                            .offset(o -> o.x(0).y(0))
                            .extent(swapchain.getExtent()));

            VkClearValue.Buffer clearValues = VkClearValue.calloc(1, stack);
            clearValues.get(0)
                    .color(it -> it.float32(0, 0.1f).float32(1, 0.1f).float32(2, 0.15f).float32(3, 1.0f));

            renderPassInfo.pClearValues(clearValues);

            vkCmdBeginRenderPass(commandBuffer, renderPassInfo, VK_SUBPASS_CONTENTS_INLINE);

            vkCmdBindPipeline(commandBuffer, VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline.getGraphicsPipeline());

            vkCmdDraw(commandBuffer, 3, 1, 0, 0);

            vkCmdEndRenderPass(commandBuffer);

            err = vkEndCommandBuffer(commandBuffer);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to record command buffer: " + err);
            }
        }
    }

    private void recreateSwapchain() {
        vkDeviceWaitIdle(ctx.getDevice());
        swapchain.recreate(swapchain.getWidth(), swapchain.getHeight());
        pipeline.recreate(swapchain);
    }

    public void onResize(int width, int height) {
        framebufferResized = true;
    }

    public void cleanup() {
        vkDeviceWaitIdle(ctx.getDevice());
        frameData.cleanup();
        pipeline.cleanup();
        swapchain.cleanup();
    }
}
