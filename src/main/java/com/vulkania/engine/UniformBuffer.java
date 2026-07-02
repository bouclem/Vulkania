package com.vulkania.engine;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkMemoryAllocateInfo;
import org.lwjgl.vulkan.VkMemoryRequirements;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.VK10.*;

public class UniformBuffer {

    private final VulkanContext ctx;
    private final long bufferSize;
    private long buffer;
    private long memory;
    private ByteBuffer mappedBuffer;

    public UniformBuffer(VulkanContext ctx, long bufferSize) {
        this.ctx = ctx;
        this.bufferSize = bufferSize;
        create();
    }

    private void create() {
        try (MemoryStack stack = stackPush()) {
            VkBufferCreateInfo bufferInfo = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(bufferSize)
                    .usage(VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE);

            LongBuffer pBuffer = stack.longs(0);
            int err = vkCreateBuffer(ctx.getDevice(), bufferInfo, null, pBuffer);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create uniform buffer: " + err);
            }
            buffer = pBuffer.get(0);

            VkMemoryRequirements memRequirements = VkMemoryRequirements.malloc(stack);
            vkGetBufferMemoryRequirements(ctx.getDevice(), buffer, memRequirements);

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
                throw new RuntimeException("Failed to allocate uniform buffer memory: " + err);
            }
            memory = pMemory.get(0);

            err = vkBindBufferMemory(ctx.getDevice(), buffer, memory, 0);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to bind uniform buffer memory: " + err);
            }

            PointerBuffer pMapped = stack.mallocPointer(1);
            err = vkMapMemory(ctx.getDevice(), memory, 0, bufferSize, 0, pMapped);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to map uniform buffer memory: " + err);
            }
            mappedBuffer = memByteBuffer(pMapped.get(0), (int) bufferSize);
        }
    }

    public void update(float[] data) {
        mappedBuffer.clear();
        FloatBuffer floatBuffer = mappedBuffer.asFloatBuffer();
        floatBuffer.put(data);
        mappedBuffer.position(0);
    }

    public void update(Matrix4fPair mvp) {
        float[] data = new float[48];
        mvp.model.get(data, 0);
        mvp.view.get(data, 16);
        mvp.proj.get(data, 32);
        update(data);
    }

    public long getBuffer() { return buffer; }
    public long getBufferSize() { return bufferSize; }

    public void cleanup() {
        if (mappedBuffer != null) {
            vkUnmapMemory(ctx.getDevice(), memory);
            mappedBuffer = null;
        }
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

    public static class Matrix4fPair {
        public final org.joml.Matrix4f model;
        public final org.joml.Matrix4f view;
        public final org.joml.Matrix4f proj;

        public Matrix4fPair(org.joml.Matrix4f model, org.joml.Matrix4f view, org.joml.Matrix4f proj) {
            this.model = model;
            this.view = view;
            this.proj = proj;
        }
    }
}
