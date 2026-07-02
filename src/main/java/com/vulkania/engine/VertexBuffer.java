package com.vulkania.engine;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandBufferBeginInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;
import org.lwjgl.vulkan.VkSubmitInfo;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;

public class VertexBuffer {

    private final VulkanContext ctx;
    private long buffer;
    private long memory;
    private int vertexCount;

    public static final int POSITION_SIZE = 3;
    public static final int COLOR_SIZE = 3;
    public static final int VERTEX_SIZE = POSITION_SIZE + COLOR_SIZE;
    public static final int VERTEX_SIZE_BYTES = VERTEX_SIZE * Float.BYTES;

    public VertexBuffer(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void create(float[] vertices) {
        vertexCount = vertices.length / VERTEX_SIZE;
        long bufferSize = (long) vertices.length * Float.BYTES;

        long stagingBuffer;
        long stagingMemory;

        try (MemoryStack stack = stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(bufferSize)
                    .usage(VK_BUFFER_USAGE_TRANSFER_SRC_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE);

            LongBuffer pBuffer = stack.longs(0);
            int err = vkCreateBuffer(ctx.getDevice(), bufferInfo, null, pBuffer);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create staging buffer: " + err);
            }
            stagingBuffer = pBuffer.get(0);

            VkMemoryRequirements memRequirements = VkMemoryRequirements.malloc(stack);
            vkGetBufferMemoryRequirements(ctx.getDevice(), stagingBuffer, memRequirements);

            int memoryTypeIndex = findMemoryType(
                    memRequirements.memoryTypeBits(),
                    VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT
            );

            VkMemoryAllocateInfo allocInfo = VkMemoryAllocateInfo.calloc(stack)
                    .sType$Default()
                    .allocationSize(memRequirements.size())
                    .memoryTypeIndex(memoryTypeIndex);

            LongBuffer pMemory = stack.longs(0);
            err = vkAllocateMemory(ctx.getDevice(), allocInfo, null, pMemory);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to allocate staging memory: " + err);
            }
            stagingMemory = pMemory.get(0);

            err = vkBindBufferMemory(ctx.getDevice(), stagingBuffer, stagingMemory, 0);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to bind staging memory: " + err);
            }

            PointerBuffer pData = stack.mallocPointer(1);
            err = vkMapMemory(ctx.getDevice(), stagingMemory, 0, bufferSize, 0, pData);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to map staging memory: " + err);
            }
            ByteBuffer byteBuffer = memByteBuffer(pData.get(0), (int) bufferSize);
            FloatBuffer floatBuffer = byteBuffer.asFloatBuffer();
            floatBuffer.put(vertices);
            vkUnmapMemory(ctx.getDevice(), stagingMemory);
        }

        try (MemoryStack stack = stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(bufferSize)
                    .usage(VK_BUFFER_USAGE_TRANSFER_DST_BIT | VK_BUFFER_USAGE_VERTEX_BUFFER_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE);

            LongBuffer pBuffer = stack.longs(0);
            int err = vkCreateBuffer(ctx.getDevice(), bufferInfo, null, pBuffer);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create vertex buffer: " + err);
            }
            buffer = pBuffer.get(0);

            VkMemoryRequirements memRequirements = VkMemoryRequirements.malloc(stack);
            vkGetBufferMemoryRequirements(ctx.getDevice(), buffer, memRequirements);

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
                throw new RuntimeException("Failed to allocate vertex buffer memory: " + err);
            }
            memory = pMemory.get(0);

            err = vkBindBufferMemory(ctx.getDevice(), buffer, memory, 0);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to bind vertex buffer memory: " + err);
            }
        }

        copyBuffer(stagingBuffer, buffer, bufferSize);

        vkDestroyBuffer(ctx.getDevice(), stagingBuffer, null);
        vkFreeMemory(ctx.getDevice(), stagingMemory, null);
    }

    private void copyBuffer(long srcBuffer, long dstBuffer, long size) {
        try (MemoryStack stack = stackPush()) {
            VkCommandBufferAllocateInfo allocInfo = VkCommandBufferAllocateInfo.calloc(stack)
                    .sType$Default()
                    .commandPool(ctx.getCommandPool())
                    .level(VK_COMMAND_BUFFER_LEVEL_PRIMARY)
                    .commandBufferCount(1);

            PointerBuffer pCommandBuffer = stack.mallocPointer(1);
            int err = vkAllocateCommandBuffers(ctx.getDevice(), allocInfo, pCommandBuffer);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to allocate copy command buffer: " + err);
            }
            VkCommandBuffer commandBuffer = new VkCommandBuffer(pCommandBuffer.get(0), ctx.getDevice());

            VkCommandBufferBeginInfo beginInfo = VkCommandBufferBeginInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT);

            vkBeginCommandBuffer(commandBuffer, beginInfo);

            VkBufferCopy.Buffer copyRegion = VkBufferCopy.calloc(1, stack)
                    .srcOffset(0)
                    .dstOffset(0)
                    .size(size);

            vkCmdCopyBuffer(commandBuffer, srcBuffer, dstBuffer, copyRegion);

            vkEndCommandBuffer(commandBuffer);

            VkSubmitInfo submitInfo = VkSubmitInfo.calloc(stack)
                    .sType$Default()
                    .pCommandBuffers(stack.pointers(commandBuffer));

            err = vkQueueSubmit(ctx.getGraphicsQueue(), submitInfo, VK_NULL_HANDLE);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to submit copy command: " + err);
            }

            vkQueueWaitIdle(ctx.getGraphicsQueue());

            vkFreeCommandBuffers(ctx.getDevice(), ctx.getCommandPool(), pCommandBuffer);
        }
    }

    public long getBuffer() { return buffer; }
    public int getVertexCount() { return vertexCount; }

    public void cleanup() {
        if (buffer != 0) {
            vkDestroyBuffer(ctx.getDevice(), buffer, null);
            buffer = 0;
        }
        if (memory != 0) {
            vkFreeMemory(ctx.getDevice(), memory, null);
            memory = 0;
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

    public static float[] createCubeVertices() {
        return new float[] {
            // Front face (red)
            -0.5f, -0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
             0.5f, -0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
             0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
             0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
            -0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 0.0f,
            -0.5f, -0.5f,  0.5f,  1.0f, 0.0f, 0.0f,

            // Back face (green)
             0.5f, -0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
            -0.5f, -0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
            -0.5f,  0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
            -0.5f,  0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
             0.5f,  0.5f, -0.5f,  0.0f, 1.0f, 0.0f,
             0.5f, -0.5f, -0.5f,  0.0f, 1.0f, 0.0f,

            // Left face (blue)
            -0.5f, -0.5f, -0.5f,  0.0f, 0.0f, 1.0f,
            -0.5f, -0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
            -0.5f,  0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
            -0.5f,  0.5f,  0.5f,  0.0f, 0.0f, 1.0f,
            -0.5f,  0.5f, -0.5f,  0.0f, 0.0f, 1.0f,
            -0.5f, -0.5f, -0.5f,  0.0f, 0.0f, 1.0f,

            // Right face (yellow)
             0.5f, -0.5f,  0.5f,  1.0f, 1.0f, 0.0f,
             0.5f, -0.5f, -0.5f,  1.0f, 1.0f, 0.0f,
             0.5f,  0.5f, -0.5f,  1.0f, 1.0f, 0.0f,
             0.5f,  0.5f, -0.5f,  1.0f, 1.0f, 0.0f,
             0.5f,  0.5f,  0.5f,  1.0f, 1.0f, 0.0f,
             0.5f, -0.5f,  0.5f,  1.0f, 1.0f, 0.0f,

            // Top face (magenta)
            -0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 1.0f,
             0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 1.0f,
             0.5f,  0.5f, -0.5f,  1.0f, 0.0f, 1.0f,
             0.5f,  0.5f, -0.5f,  1.0f, 0.0f, 1.0f,
            -0.5f,  0.5f, -0.5f,  1.0f, 0.0f, 1.0f,
            -0.5f,  0.5f,  0.5f,  1.0f, 0.0f, 1.0f,

            // Bottom face (cyan)
            -0.5f, -0.5f, -0.5f,  0.0f, 1.0f, 1.0f,
             0.5f, -0.5f, -0.5f,  0.0f, 1.0f, 1.0f,
             0.5f, -0.5f,  0.5f,  0.0f, 1.0f, 1.0f,
             0.5f, -0.5f,  0.5f,  0.0f, 1.0f, 1.0f,
            -0.5f, -0.5f,  0.5f,  0.0f, 1.0f, 1.0f,
            -0.5f, -0.5f, -0.5f,  0.0f, 1.0f, 1.0f,
        };
    }
}
