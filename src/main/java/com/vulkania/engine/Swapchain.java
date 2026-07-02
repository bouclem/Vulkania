package com.vulkania.engine;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.IntBuffer;
import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.vulkan.VK10.*;

public class Swapchain {

    private final VulkanContext ctx;
    private long swapchain;
    private long[] images;
    private long[] imageViews;
    private int imageFormat;
    private VkExtent2D extent;

    public Swapchain(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void create(int width, int height) {
        try (MemoryStack stack = stackPush()) {
            VkSurfaceCapabilitiesKHR capabilities = VkSurfaceCapabilitiesKHR.calloc(stack);
            vkGetPhysicalDeviceSurfaceCapabilitiesKHR(ctx.getPhysicalDevice(), ctx.getSurface(), capabilities);

            VkSurfaceFormatKHR.Buffer formats = getSurfaceFormats(stack);
            VkSurfaceFormatKHR surfaceFormat = chooseSurfaceFormat(formats);
            int presentMode = choosePresentMode(stack);
            extent = chooseExtent(capabilities, width, height);

            int imageCount = capabilities.minImageCount() + 1;
            if (capabilities.maxImageCount() > 0 && imageCount > capabilities.maxImageCount()) {
                imageCount = capabilities.maxImageCount();
            }

            VkSwapchainCreateInfoKHR createInfo = VkSwapchainCreateInfoKHR.calloc(stack)
                    .sType$Default()
                    .surface(ctx.getSurface())
                    .minImageCount(imageCount)
                    .imageFormat(surfaceFormat.format())
                    .imageColorSpace(surfaceFormat.colorSpace())
                    .imageExtent(extent)
                    .imageArrayLayers(1)
                    .imageUsage(VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT)
                    .preTransform(capabilities.currentTransform())
                    .compositeAlpha(VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR)
                    .presentMode(presentMode)
                    .clipped(true);

            int graphicsFamily = ctx.getGraphicsQueueFamily();
            int presentFamily = ctx.getPresentQueueFamily();
            if (graphicsFamily != presentFamily) {
                createInfo.imageSharingMode(VK_SHARING_MODE_CONCURRENT)
                        .pQueueFamilyIndices(stack.ints(graphicsFamily, presentFamily));
            } else {
                createInfo.imageSharingMode(VK_SHARING_MODE_EXCLUSIVE);
            }

            LongBuffer pSwapchain = stack.longs(0);
            int err = vkCreateSwapchainKHR(ctx.getDevice(), createInfo, null, pSwapchain);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create swapchain: " + err);
            }
            swapchain = pSwapchain.get(0);

            imageFormat = surfaceFormat.format();

            IntBuffer pImageCount = stack.ints(0);
            vkGetSwapchainImagesKHR(ctx.getDevice(), swapchain, pImageCount, null);
            images = new long[pImageCount.get(0)];
            LongBuffer pImages = stack.mallocLong(pImageCount.get(0));
            vkGetSwapchainImagesKHR(ctx.getDevice(), swapchain, pImageCount, pImages);
            for (int i = 0; i < pImageCount.get(0); i++) {
                images[i] = pImages.get(i);
            }

            imageViews = new long[images.length];
            for (int i = 0; i < images.length; i++) {
                imageViews[i] = createImageView(images[i], imageFormat);
            }
        }
    }

    private VkSurfaceFormatKHR.Buffer getSurfaceFormats(MemoryStack stack) {
        IntBuffer formatCount = stack.ints(0);
        vkGetPhysicalDeviceSurfaceFormatsKHR(ctx.getPhysicalDevice(), ctx.getSurface(), formatCount, (VkSurfaceFormatKHR.Buffer) null);
        VkSurfaceFormatKHR.Buffer formats = VkSurfaceFormatKHR.malloc(formatCount.get(0), stack);
        vkGetPhysicalDeviceSurfaceFormatsKHR(ctx.getPhysicalDevice(), ctx.getSurface(), formatCount, formats);
        return formats;
    }

    private VkSurfaceFormatKHR chooseSurfaceFormat(VkSurfaceFormatKHR.Buffer formats) {
        for (int i = 0; i < formats.capacity(); i++) {
            VkSurfaceFormatKHR fmt = formats.get(i);
            if (fmt.format() == VK_FORMAT_B8G8R8A8_SRGB
                    && fmt.colorSpace() == VK_COLOR_SPACE_SRGB_NONLINEAR_KHR) {
                return fmt;
            }
        }
        return formats.get(0);
    }

    private int choosePresentMode(MemoryStack stack) {
        IntBuffer presentModeCount = stack.ints(0);
        vkGetPhysicalDeviceSurfacePresentModesKHR(ctx.getPhysicalDevice(), ctx.getSurface(), presentModeCount, (IntBuffer) null);
        IntBuffer presentModes = stack.mallocInt(presentModeCount.get(0));
        vkGetPhysicalDeviceSurfacePresentModesKHR(ctx.getPhysicalDevice(), ctx.getSurface(), presentModeCount, presentModes);

        for (int i = 0; i < presentModes.capacity(); i++) {
            if (presentModes.get(i) == VK_PRESENT_MODE_MAILBOX_KHR) {
                return VK_PRESENT_MODE_MAILBOX_KHR;
            }
        }
        return VK_PRESENT_MODE_FIFO_KHR;
    }

    private VkExtent2D chooseExtent(VkSurfaceCapabilitiesKHR capabilities, int width, int height) {
        if (capabilities.currentExtent().width() != 0xFFFFFFFF) {
            return capabilities.currentExtent();
        }
        VkExtent2D actualExtent = VkExtent2D.calloc();
        actualExtent.width(Math.max(capabilities.minImageExtent().width(),
                Math.min(capabilities.maxImageExtent().width(), width)));
        actualExtent.height(Math.max(capabilities.minImageExtent().height(),
                Math.min(capabilities.maxImageExtent().height(), height)));
        return actualExtent;
    }

    private long createImageView(long image, int format) {
        try (MemoryStack stack = stackPush()) {
            VkImageViewCreateInfo createInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(image)
                    .viewType(VK_IMAGE_VIEW_TYPE_2D)
                    .format(format)
                    .subresourceRange(it -> it
                            .aspectMask(VK_IMAGE_ASPECT_COLOR_BIT)
                            .baseMipLevel(0)
                            .levelCount(1)
                            .baseArrayLayer(0)
                            .layerCount(1));

            LongBuffer pImageView = stack.longs(0);
            int err = vkCreateImageView(ctx.getDevice(), createInfo, null, pImageView);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create image view: " + err);
            }
            return pImageView.get(0);
        }
    }

    public long getSwapchain() { return swapchain; }
    public long[] getImages() { return images; }
    public long[] getImageViews() { return imageViews; }
    public int getImageFormat() { return imageFormat; }
    public VkExtent2D getExtent() { return extent; }
    public int getWidth() { return extent.width(); }
    public int getHeight() { return extent.height(); }

    public void cleanup() {
        for (long imageView : imageViews) {
            if (imageView != 0) {
                vkDestroyImageView(ctx.getDevice(), imageView, null);
            }
        }
        if (swapchain != 0) {
            vkDestroySwapchainKHR(ctx.getDevice(), swapchain, null);
        }
    }

    public void recreate(int width, int height) {
        cleanup();
        create(width, height);
    }
}
