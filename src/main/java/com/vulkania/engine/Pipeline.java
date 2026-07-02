package com.vulkania.engine;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.LongBuffer;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.vulkan.VK10.*;

public class Pipeline {

    private final VulkanContext ctx;
    private long renderPass;
    private long pipelineLayout;
    private long graphicsPipeline;
    private long[] framebuffers;
    private long descriptorSetLayout;
    private DepthBuffer depthBuffer;

    public Pipeline(VulkanContext ctx) {
        this.ctx = ctx;
    }

    public void create(Swapchain swapchain, long descriptorSetLayout) {
        this.descriptorSetLayout = descriptorSetLayout;
        depthBuffer = new DepthBuffer(ctx);
        depthBuffer.create(swapchain.getWidth(), swapchain.getHeight());
        createRenderPass(swapchain.getImageFormat());
        createGraphicsPipeline(swapchain.getWidth(), swapchain.getHeight());
        createFramebuffers(swapchain);
    }

    private void createRenderPass(int imageFormat) {
        try (MemoryStack stack = stackPush()) {
            VkAttachmentDescription.Buffer attachments = VkAttachmentDescription.calloc(2, stack);
            attachments.get(0)
                    .format(imageFormat)
                    .samples(VK_SAMPLE_COUNT_1_BIT)
                    .loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR)
                    .storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                    .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE)
                    .stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED)
                    .finalLayout(VK_IMAGE_LAYOUT_PRESENT_SRC_KHR);
            attachments.get(1)
                    .format(depthBuffer.getDepthFormat())
                    .samples(VK_SAMPLE_COUNT_1_BIT)
                    .loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR)
                    .storeOp(VK_ATTACHMENT_STORE_OP_DONT_CARE)
                    .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE)
                    .stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED)
                    .finalLayout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);

            VkAttachmentReference.Buffer colorAttachmentRef = VkAttachmentReference.calloc(1, stack);
            colorAttachmentRef.get(0)
                    .attachment(0)
                    .layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);

            VkAttachmentReference.Buffer depthAttachmentRef = VkAttachmentReference.calloc(1, stack);
            depthAttachmentRef.get(0)
                    .attachment(1)
                    .layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);

            VkSubpassDescription.Buffer subpasses = VkSubpassDescription.calloc(1, stack)
                    .pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS)
                    .colorAttachmentCount(1)
                    .pColorAttachments(colorAttachmentRef)
                    .pDepthStencilAttachment(depthAttachmentRef.get(0));

            VkSubpassDependency.Buffer dependencies = VkSubpassDependency.calloc(1, stack);
            dependencies.get(0)
                    .srcSubpass(VK_SUBPASS_EXTERNAL)
                    .dstSubpass(0)
                    .srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT)
                    .srcAccessMask(VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT)
                    .dstStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT)
                    .dstAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT);

            VkRenderPassCreateInfo renderPassInfo = VkRenderPassCreateInfo.calloc(stack)
                    .sType$Default()
                    .pAttachments(attachments)
                    .pSubpasses(subpasses)
                    .pDependencies(dependencies);

            LongBuffer pRenderPass = stack.longs(0);
            int err = vkCreateRenderPass(ctx.getDevice(), renderPassInfo, null, pRenderPass);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create render pass: " + err);
            }
            renderPass = pRenderPass.get(0);
        }
    }

    private void createGraphicsPipeline(int width, int height) {
        try (MemoryStack stack = stackPush()) {
            ShaderUtils.SPIRV vertShader = ShaderUtils.compileShaderFile(
                    "shaders/triangle.vert", ShaderUtils.ShaderKind.VERTEX_SHADER);
            ShaderUtils.SPIRV fragShader = ShaderUtils.compileShaderFile(
                    "shaders/triangle.frag", ShaderUtils.ShaderKind.FRAGMENT_SHADER);

            VkShaderModuleCreateInfo.Buffer shaderModules = VkShaderModuleCreateInfo.calloc(2, stack);
            shaderModules.get(0)
                    .sType$Default()
                    .pCode(vertShader.bytecode());
            shaderModules.get(1)
                    .sType$Default()
                    .pCode(fragShader.bytecode());

            LongBuffer pVertModule = stack.mallocLong(1);
            LongBuffer pFragModule = stack.mallocLong(1);
            vkCreateShaderModule(ctx.getDevice(), shaderModules.get(0), null, pVertModule);
            vkCreateShaderModule(ctx.getDevice(), shaderModules.get(1), null, pFragModule);
            long vertModule = pVertModule.get(0);
            long fragModule = pFragModule.get(0);

            VkPipelineShaderStageCreateInfo.Buffer shaderStages =
                    VkPipelineShaderStageCreateInfo.calloc(2, stack);
            shaderStages.get(0)
                    .sType$Default()
                    .stage(VK_SHADER_STAGE_VERTEX_BIT)
                    .module(vertModule)
                    .pName(stack.UTF8("main"));
            shaderStages.get(1)
                    .sType$Default()
                    .stage(VK_SHADER_STAGE_FRAGMENT_BIT)
                    .module(fragModule)
                    .pName(stack.UTF8("main"));

            VkVertexInputBindingDescription.Buffer bindingDescription =
                    VkVertexInputBindingDescription.calloc(1, stack)
                            .binding(0)
                            .stride(VertexBuffer.VERTEX_SIZE_BYTES)
                            .inputRate(VK_VERTEX_INPUT_RATE_VERTEX);

            VkVertexInputAttributeDescription.Buffer attributeDescriptions =
                    VkVertexInputAttributeDescription.calloc(2, stack);
            attributeDescriptions.get(0)
                    .binding(0)
                    .location(0)
                    .format(VK_FORMAT_R32G32B32_SFLOAT)
                    .offset(0);
            attributeDescriptions.get(1)
                    .binding(0)
                    .location(1)
                    .format(VK_FORMAT_R32G32B32_SFLOAT)
                    .offset(3 * Float.BYTES);

            VkPipelineVertexInputStateCreateInfo vertexInputInfo =
                    VkPipelineVertexInputStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .pVertexBindingDescriptions(bindingDescription)
                            .pVertexAttributeDescriptions(attributeDescriptions);

            VkPipelineInputAssemblyStateCreateInfo inputAssembly =
                    VkPipelineInputAssemblyStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .topology(VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST)
                            .primitiveRestartEnable(false);

            VkViewport.Buffer viewport = VkViewport.calloc(1, stack);
            viewport.get(0)
                    .x(0.0f)
                    .y(0.0f)
                    .width(width)
                    .height(height)
                    .minDepth(0.0f)
                    .maxDepth(1.0f);

            VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack);
            scissor.get(0)
                    .offset(it -> it.x(0).y(0))
                    .extent(it -> it.width(width).height(height));

            VkPipelineViewportStateCreateInfo viewportState =
                    VkPipelineViewportStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .viewportCount(1)
                            .pViewports(viewport)
                            .scissorCount(1)
                            .pScissors(scissor);

            VkPipelineRasterizationStateCreateInfo rasterizer =
                    VkPipelineRasterizationStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .depthClampEnable(false)
                            .rasterizerDiscardEnable(false)
                            .polygonMode(VK_POLYGON_MODE_FILL)
                            .lineWidth(1.0f)
                            .cullMode(VK_CULL_MODE_BACK_BIT)
                            .frontFace(VK_FRONT_FACE_CLOCKWISE)
                            .depthBiasEnable(false);

            VkPipelineMultisampleStateCreateInfo multisampling =
                    VkPipelineMultisampleStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .sampleShadingEnable(false)
                            .rasterizationSamples(VK_SAMPLE_COUNT_1_BIT);

            VkPipelineColorBlendAttachmentState.Buffer colorBlendAttachment =
                    VkPipelineColorBlendAttachmentState.calloc(1, stack)
                            .colorWriteMask(VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT
                                    | VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT)
                            .blendEnable(false);

            VkPipelineColorBlendStateCreateInfo colorBlending =
                    VkPipelineColorBlendStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .logicOpEnable(false)
                            .pAttachments(colorBlendAttachment);

            VkPipelineDepthStencilStateCreateInfo depthStencil =
                    VkPipelineDepthStencilStateCreateInfo.calloc(stack)
                            .sType$Default()
                            .depthTestEnable(true)
                            .depthWriteEnable(true)
                            .depthCompareOp(VK_COMPARE_OP_LESS)
                            .depthBoundsTestEnable(false)
                            .stencilTestEnable(false);

            VkPipelineLayoutCreateInfo pipelineLayoutInfo =
                    VkPipelineLayoutCreateInfo.calloc(stack)
                            .sType$Default()
                            .pSetLayouts(stack.longs(descriptorSetLayout));

            LongBuffer pPipelineLayout = stack.longs(0);
            int err = vkCreatePipelineLayout(ctx.getDevice(), pipelineLayoutInfo, null, pPipelineLayout);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create pipeline layout: " + err);
            }
            pipelineLayout = pPipelineLayout.get(0);

            VkGraphicsPipelineCreateInfo.Buffer pipelineInfo =
                    VkGraphicsPipelineCreateInfo.calloc(1, stack)
                            .sType$Default()
                            .stageCount(2)
                            .pStages(shaderStages)
                            .pVertexInputState(vertexInputInfo)
                            .pInputAssemblyState(inputAssembly)
                            .pViewportState(viewportState)
                            .pRasterizationState(rasterizer)
                            .pMultisampleState(multisampling)
                            .pColorBlendState(colorBlending)
                            .pDepthStencilState(depthStencil)
                            .layout(pipelineLayout)
                            .renderPass(renderPass)
                            .subpass(0);

            LongBuffer pGraphicsPipeline = stack.longs(0);
            err = vkCreateGraphicsPipelines(ctx.getDevice(), 0, pipelineInfo, null, pGraphicsPipeline);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create graphics pipeline: " + err);
            }
            graphicsPipeline = pGraphicsPipeline.get(0);

            vkDestroyShaderModule(ctx.getDevice(), vertModule, null);
            vkDestroyShaderModule(ctx.getDevice(), fragModule, null);
            vertShader.free();
            fragShader.free();
        }
    }

    private void createFramebuffers(Swapchain swapchain) {
        long[] imageViews = swapchain.getImageViews();
        framebuffers = new long[imageViews.length];

        try (MemoryStack stack = stackPush()) {
            for (int i = 0; i < imageViews.length; i++) {
                LongBuffer pAttachments = stack.longs(imageViews[i], depthBuffer.getDepthImageView());

                VkFramebufferCreateInfo framebufferInfo = VkFramebufferCreateInfo.calloc(stack)
                        .sType$Default()
                        .renderPass(renderPass)
                        .pAttachments(pAttachments)
                        .width(swapchain.getWidth())
                        .height(swapchain.getHeight())
                        .layers(1);

                LongBuffer pFramebuffer = stack.longs(0);
                int err = vkCreateFramebuffer(ctx.getDevice(), framebufferInfo, null, pFramebuffer);
                if (err != VK_SUCCESS) {
                    throw new RuntimeException("Failed to create framebuffer: " + err);
                }
                framebuffers[i] = pFramebuffer.get(0);
            }
        }
    }

    public long getRenderPass() { return renderPass; }
    public long getPipelineLayout() { return pipelineLayout; }
    public long getGraphicsPipeline() { return graphicsPipeline; }
    public long[] getFramebuffers() { return framebuffers; }

    public void cleanup() {
        if (depthBuffer != null) {
            depthBuffer.cleanup();
        }
        for (long fb : framebuffers) {
            if (fb != 0) {
                vkDestroyFramebuffer(ctx.getDevice(), fb, null);
            }
        }
        if (graphicsPipeline != 0) {
            vkDestroyPipeline(ctx.getDevice(), graphicsPipeline, null);
        }
        if (pipelineLayout != 0) {
            vkDestroyPipelineLayout(ctx.getDevice(), pipelineLayout, null);
        }
        if (renderPass != 0) {
            vkDestroyRenderPass(ctx.getDevice(), renderPass, null);
        }
    }

    public void recreate(Swapchain swapchain) {
        cleanup();
        create(swapchain, descriptorSetLayout);
    }
}
