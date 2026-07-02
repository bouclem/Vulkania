package com.vulkania.engine;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.VK10.*;

public class DescriptorSetManager {

    private final VulkanContext ctx;
    private long descriptorSetLayout;
    private long descriptorPool;
    private long[] descriptorSets;

    public static final int UBO_SIZE = 16 * 3 * Float.BYTES;

    public DescriptorSetManager(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void init(UniformBuffer[] uniformBuffers) {
        createDescriptorSetLayout();
        createDescriptorPool();
        createDescriptorSets(uniformBuffers);
    }

    private void createDescriptorSetLayout() {
        try (MemoryStack stack = stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer layoutBinding =
                    VkDescriptorSetLayoutBinding.calloc(1, stack)
                            .binding(0)
                            .descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                            .descriptorCount(1)
                            .stageFlags(VK_SHADER_STAGE_VERTEX_BIT);

            VkDescriptorSetLayoutCreateInfo layoutInfo = VkDescriptorSetLayoutCreateInfo.calloc(stack)
                    .sType$Default()
                    .pBindings(layoutBinding);

            LongBuffer pDescriptorSetLayout = stack.longs(0);
            int err = vkCreateDescriptorSetLayout(ctx.getDevice(), layoutInfo, null, pDescriptorSetLayout);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create descriptor set layout: " + err);
            }
            descriptorSetLayout = pDescriptorSetLayout.get(0);
        }
    }

    private void createDescriptorPool() {
        try (MemoryStack stack = stackPush()) {
            VkDescriptorPoolSize.Buffer poolSize = VkDescriptorPoolSize.calloc(1, stack)
                    .type(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                    .descriptorCount(FrameData.getMaxFramesInFlight());

            VkDescriptorPoolCreateInfo poolInfo = VkDescriptorPoolCreateInfo.calloc(stack)
                    .sType$Default()
                    .maxSets(FrameData.getMaxFramesInFlight())
                    .pPoolSizes(poolSize);

            LongBuffer pDescriptorPool = stack.longs(0);
            int err = vkCreateDescriptorPool(ctx.getDevice(), poolInfo, null, pDescriptorPool);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create descriptor pool: " + err);
            }
            descriptorPool = pDescriptorPool.get(0);
        }
    }

    private void createDescriptorSets(UniformBuffer[] uniformBuffers) {
        int count = FrameData.getMaxFramesInFlight();
        descriptorSets = new long[count];

        try (MemoryStack stack = stackPush()) {
            LongBuffer pSetLayouts = stack.mallocLong(count);
            for (int i = 0; i < count; i++) {
                pSetLayouts.put(i, descriptorSetLayout);
            }

            VkDescriptorSetAllocateInfo allocInfo = VkDescriptorSetAllocateInfo.calloc(stack)
                    .sType$Default()
                    .descriptorPool(descriptorPool)
                    .pSetLayouts(pSetLayouts);

            LongBuffer pDescriptorSets = stack.mallocLong(count);
            int err = vkAllocateDescriptorSets(ctx.getDevice(), allocInfo, pDescriptorSets);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to allocate descriptor sets: " + err);
            }

            for (int i = 0; i < count; i++) {
                descriptorSets[i] = pDescriptorSets.get(i);

                VkDescriptorBufferInfo.Buffer bufferInfo = VkDescriptorBufferInfo.calloc(1, stack)
                        .buffer(uniformBuffers[i].getBuffer())
                        .offset(0)
                        .range(UBO_SIZE);

                VkWriteDescriptorSet.Buffer descriptorWrite = VkWriteDescriptorSet.calloc(1, stack)
                        .sType$Default()
                        .dstSet(descriptorSets[i])
                        .dstBinding(0)
                        .dstArrayElement(0)
                        .descriptorType(VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER)
                        .descriptorCount(1)
                        .pBufferInfo(bufferInfo);

                vkUpdateDescriptorSets(ctx.getDevice(), descriptorWrite, null);
            }
        }
    }

    public long getDescriptorSetLayout() { return descriptorSetLayout; }
    public long[] getDescriptorSets() { return descriptorSets; }

    public void cleanup() {
        if (descriptorPool != 0) {
            vkDestroyDescriptorPool(ctx.getDevice(), descriptorPool, null);
            descriptorPool = 0;
        }
        if (descriptorSetLayout != 0) {
            vkDestroyDescriptorSetLayout(ctx.getDevice(), descriptorSetLayout, null);
            descriptorSetLayout = 0;
        }
    }
}
