package com.vulkania.engine;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.IntBuffer;
import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.VK10.*;

public class DepthBuffer {

    private final VulkanContext ctx;
    private long depthImage;
    private long depthImageMemory;
    private long depthImageView;
    private int depthFormat;

    public DepthBuffer(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void create(int width, int height) {
        depthFormat = findDepthFormat();

        try (MemoryStack stack = stackPush()) {
            VkImageCreateInfo imageInfo = VkImageCreateInfo.calloc(stack)
                    .sType$Default()
                    .imageType(VK_IMAGE_TYPE_2D)
                    .format(depthFormat)
                    .extent(it -> it.width(width).height(height).depth(1))
                    .mipLevels(1)
                    .arrayLayers(1)
                    .samples(VK_SAMPLE_COUNT_1_BIT)
                    .tiling(VK_IMAGE_TILING_OPTIMAL)
                    .usage(VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED);

            LongBuffer pImage = stack.longs(0);
            int err = vkCreateImage(ctx.getDevice(), imageInfo, null, pImage);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create depth image: " + err);
            }
            depthImage = pImage.get(0);

            VkMemoryRequirements memRequirements = VkMemoryRequirements.malloc(stack);
            vkGetImageMemoryRequirements(ctx.getDevice(), depthImage, memRequirements);

            int memoryTypeIndex = findMemoryType(
                    memRequirements.memoryTypeBits(),
                    VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT
            );

            VkMemoryAllocateInfo allocInfo = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .allocationSize(memRequirements.size())
                    .memoryTypeIndex(memoryTypeIndex);

            LongBuffer pMemory = stack.longs(0);
            err = vkAllocateMemory(ctx.getDevice(), allocInfo, null, pMemory);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to allocate depth image memory: " + err);
            }
            depthImageMemory = pMemory.get(0);

            err = vkBindImageMemory(ctx.getDevice(), depthImage, depthImageMemory, 0);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to bind depth image memory: " + err);
            }

            VkImageViewCreateInfo viewInfo = VkImageViewCreateInfo.calloc(stack)
                    .sType$Default()
                    .image(depthImage)
                    .viewType(VK_IMAGE_VIEW_TYPE_2D)
                    .format(depthFormat)
                    .subresourceRange(it -> it
                            .aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT)
                            .baseMipLevel(0)
                            .levelCount(1)
                            .baseArrayLayer(0)
                            .layerCount(1));

            LongBuffer pView = stack.longs(0);
            err = vkCreateImageView(ctx.getDevice(), viewInfo, null, pView);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create depth image view: " + err);
            }
            depthImageView = pView.get(0);
        }
    }

    private int findDepthFormat() {
        return findSupportedFormat(
                new int[]{VK_FORMAT_D32_SFLOAT, VK_FORMAT_D32_SFLOAT_S8_UINT, VK_FORMAT_D24_UNORM_S8_UINT},
                VK_IMAGE_TILING_OPTIMAL,
                VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT
        );
    }

    private int findSupportedFormat(int[] candidates, int tiling, int features) {
        try (MemoryStack stack = stackPush()) {
            VkFormatProperties props = VkFormatProperties.malloc(stack);
            for (int format : candidates) {
                vkGetPhysicalDeviceFormatProperties(ctx.getPhysicalDevice(), format, props);
                if (tiling == VK_IMAGE_TILING_LINEAR
                        && (props.linearTilingFeatures() & features) == features) {
                    return format;
                } else if (tiling == VK_IMAGE_TILING_OPTIMAL
                        && (props.optimalTilingFeatures() & features) == features) {
                    return format;
                }
            }
            throw new RuntimeException("Failed to find supported format");
        }
    }

    private int findMemoryType(int typeFilter, int propertyFlags) {
        try (MemoryStack stack = stackPush()) {
            VkPhysicalDeviceMemoryProperties memProperties = VkPhysicalDeviceMemoryProperties.malloc(stack);
            vkGetPhysicalDeviceMemoryProperties(ctx.getPhysicalDevice(), memProperties);

            for (int i = 0; i < memProperties.memoryTypeCount(); i++) {
                if ((typeFilter & (1 << i)) != 0
                        && (memProperties.memoryTypes(i).propertyFlags() & propertyFlags) == propertyFlags) {
                    return i;
                }
            }
            throw new RuntimeException("Failed to find suitable memory type");
        }
    }

    public long getDepthImageView() { return depthImageView; }
    public int getDepthFormat() { return depthFormat; }

    public void cleanup() {
        if (depthImageView != 0) {
            vkDestroyImageView(ctx.getDevice(), depthImageView, null);
            depthImageView = 0;
        }
        if (depthImage != 0) {
            vkDestroyImage(ctx.getDevice(), depthImage, null);
            depthImage = 0;
        }
        if (depthImageMemory != 0) {
            vkFreeMemory(ctx.getDevice(), depthImageMemory, null);
            depthImageMemory = 0;
        }
    }
}
