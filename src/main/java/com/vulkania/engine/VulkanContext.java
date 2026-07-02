package com.vulkania.engine;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.HashSet;
import java.util.Set;

import static org.lwjgl.glfw.GLFWVulkan.glfwGetRequiredInstanceExtensions;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.*;
import static org.lwjgl.vulkan.EXTDebugUtils.*;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.vulkan.VK10.*;

public class VulkanContext {

    private static final boolean ENABLE_VALIDATION_LAYERS =
            Boolean.parseBoolean(System.getProperty("vulkania.validation", "true"));

    private VkInstance instance;
    private long debugMessenger;
    private long surface;
    private VkPhysicalDevice physicalDevice;
    private VkDevice device;
    private VkQueue graphicsQueue;
    private VkQueue presentQueue;
    private int graphicsQueueFamily = -1;
    private int presentQueueFamily = -1;
    private long commandPool;

    private static final Set<String> VALIDATION_LAYERS = new HashSet<>();
    static {
        if (ENABLE_VALIDATION_LAYERS) {
            VALIDATION_LAYERS.add("VK_LAYER_KHRONOS_validation");
        }
    }

    private static final Set<String> DEVICE_EXTENSIONS = new HashSet<>();
    static {
        DEVICE_EXTENSIONS.add(VK_KHR_SWAPCHAIN_EXTENSION_NAME);
    }

    public void init(Window window) {
        createInstance();
        setupDebugMessenger();
        createSurface(window);
        pickPhysicalDevice();
        createLogicalDevice();
        createCommandPool();
    }

    private void createInstance() {
        try (MemoryStack stack = stackPush()) {
            if (ENABLE_VALIDATION_LAYERS && !checkValidationLayerSupport()) {
                System.err.println("Validation layers requested but not available, disabling");
            }

            VkApplicationInfo appInfo = VkApplicationInfo.calloc(stack)
                    .sType$Default()
                    .pApplicationName(stack.UTF8("Vulkania"))
                    .applicationVersion(VK_MAKE_VERSION(0, 1, 0))
                    .pEngineName(stack.UTF8("Vulkania Engine"))
                    .engineVersion(VK_MAKE_VERSION(0, 1, 0))
                    .apiVersion(VK_API_VERSION_1_0);

            PointerBuffer requiredExtensions = glfwGetRequiredInstanceExtensions();
            if (requiredExtensions == null) {
                throw new RuntimeException("glfwGetRequiredInstanceExtensions failed");
            }

            PointerBuffer ppEnabledExtensionNames;
            if (ENABLE_VALIDATION_LAYERS) {
                ppEnabledExtensionNames = memAllocPointer(requiredExtensions.remaining() + 1);
                ppEnabledExtensionNames.put(requiredExtensions);
                ppEnabledExtensionNames.put(stack.UTF8(VK_EXT_DEBUG_UTILS_EXTENSION_NAME));
                ppEnabledExtensionNames.flip();
            } else {
                ppEnabledExtensionNames = requiredExtensions;
            }

            PointerBuffer ppEnabledLayerNames = null;
            if (ENABLE_VALIDATION_LAYERS) {
                ppEnabledLayerNames = allocLayerBuffer(stack);
            }

            VkInstanceCreateInfo createInfo = VkInstanceCreateInfo.calloc(stack)
                    .sType$Default()
                    .pApplicationInfo(appInfo)
                    .ppEnabledExtensionNames(ppEnabledExtensionNames);

            if (ppEnabledLayerNames != null) {
                createInfo.ppEnabledLayerNames(ppEnabledLayerNames);
            }

            PointerBuffer pInstance = stack.mallocPointer(1);
            int err = vkCreateInstance(createInfo, null, pInstance);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create VkInstance: " + err);
            }

            instance = new VkInstance(pInstance.get(0), createInfo);
        }
    }

    private PointerBuffer allocLayerBuffer(MemoryStack stack) {
        PointerBuffer buffer = stack.mallocPointer(VALIDATION_LAYERS.size());
        for (String layer : VALIDATION_LAYERS) {
            buffer.put(stack.UTF8(layer));
        }
        buffer.flip();
        return buffer;
    }

    private boolean checkValidationLayerSupport() {
        try (MemoryStack stack = stackPush()) {
            IntBuffer layerCount = stack.ints(0);
            vkEnumerateInstanceLayerProperties(layerCount, null);

            VkLayerProperties.Buffer availableLayers = VkLayerProperties.malloc(layerCount.get(0), stack);
            vkEnumerateInstanceLayerProperties(layerCount, availableLayers);

            Set<String> availableSet = new HashSet<>();
            for (int i = 0; i < availableLayers.capacity(); i++) {
                availableSet.add(availableLayers.get(i).layerNameString());
            }

            for (String layer : VALIDATION_LAYERS) {
                if (!availableSet.contains(layer)) {
                    return false;
                }
            }
            return true;
        }
    }

    private void setupDebugMessenger() {
        if (!ENABLE_VALIDATION_LAYERS) return;

        try (MemoryStack stack = stackPush()) {
            VkDebugUtilsMessengerCreateInfoEXT createInfo = VkDebugUtilsMessengerCreateInfoEXT.calloc(stack)
                    .sType$Default()
                    .messageSeverity(VK_DEBUG_UTILS_MESSAGE_SEVERITY_WARNING_BIT_EXT
                            | VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT)
                    .messageType(VK_DEBUG_UTILS_MESSAGE_TYPE_GENERAL_BIT_EXT
                            | VK_DEBUG_UTILS_MESSAGE_TYPE_VALIDATION_BIT_EXT
                            | VK_DEBUG_UTILS_MESSAGE_TYPE_PERFORMANCE_BIT_EXT)
                    .pfnUserCallback((messageSeverity, messageTypes, pCallbackData, pUserData) -> {
                        VkDebugUtilsMessengerCallbackDataEXT callbackData =
                                VkDebugUtilsMessengerCallbackDataEXT.create(pCallbackData);
                        System.err.println("Validation Layer: " + callbackData.pMessageString());
                        return VK_FALSE;
                    });

            LongBuffer pDebugMessenger = stack.longs(0);
            int err = vkCreateDebugUtilsMessengerEXT(instance, createInfo, null, pDebugMessenger);
            if (err != VK_SUCCESS) {
                System.err.println("Failed to set up debug messenger: " + err);
            } else {
                debugMessenger = pDebugMessenger.get(0);
            }
        }
    }

    private void createSurface(Window window) {
        try (MemoryStack stack = stackPush()) {
            LongBuffer pSurface = stack.longs(0);
            int err = org.lwjgl.glfw.GLFWVulkan.glfwCreateWindowSurface(
                    instance, window.getHandle(), null, pSurface);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create window surface: " + err);
            }
            surface = pSurface.get(0);
        }
    }

    private void pickPhysicalDevice() {
        try (MemoryStack stack = stackPush()) {
            IntBuffer deviceCount = stack.ints(0);
            vkEnumeratePhysicalDevices(instance, deviceCount, null);
            if (deviceCount.get(0) == 0) {
                throw new RuntimeException("Failed to find GPUs with Vulkan support");
            }

            PointerBuffer pPhysicalDevices = stack.mallocPointer(deviceCount.get(0));
            vkEnumeratePhysicalDevices(instance, deviceCount, pPhysicalDevices);

            for (int i = 0; i < pPhysicalDevices.capacity(); i++) {
                VkPhysicalDevice dev = new VkPhysicalDevice(pPhysicalDevices.get(i), instance);
                if (isDeviceSuitable(dev)) {
                    physicalDevice = dev;
                    break;
                }
            }

            if (physicalDevice == null) {
                throw new RuntimeException("Failed to find a suitable GPU");
            }
        }
    }

    private boolean isDeviceSuitable(VkPhysicalDevice dev) {
        QueueFamilyIndices indices = findQueueFamilies(dev);
        boolean extensionsSupported = checkDeviceExtensionSupport(dev);
        boolean swapchainAdequate = false;
        if (extensionsSupported) {
            try (MemoryStack stack = stackPush()) {
                IntBuffer formatCount = stack.ints(0);
                vkGetPhysicalDeviceSurfaceFormatsKHR(dev, surface, formatCount, null);
                IntBuffer presentModeCount = stack.ints(0);
                vkGetPhysicalDeviceSurfacePresentModesKHR(dev, surface, presentModeCount, null);
                swapchainAdequate = formatCount.get(0) > 0 && presentModeCount.get(0) > 0;
            }
        }
        return indices.isComplete() && extensionsSupported && swapchainAdequate;
    }

    private boolean checkDeviceExtensionSupport(VkPhysicalDevice dev) {
        try (MemoryStack stack = stackPush()) {
            IntBuffer extensionCount = stack.ints(0);
            vkEnumerateDeviceExtensionProperties(dev, (ByteBuffer) null, extensionCount, null);

            VkExtensionProperties.Buffer availableExtensions =
                    VkExtensionProperties.malloc(extensionCount.get(0), stack);
            vkEnumerateDeviceExtensionProperties(dev, (ByteBuffer) null, extensionCount, availableExtensions);

            Set<String> availableSet = new HashSet<>();
            for (int i = 0; i < availableExtensions.capacity(); i++) {
                availableSet.add(availableExtensions.get(i).extensionNameString());
            }

            for (String ext : DEVICE_EXTENSIONS) {
                if (!availableSet.contains(ext)) {
                    return false;
                }
            }
            return true;
        }
    }

    private QueueFamilyIndices findQueueFamilies(VkPhysicalDevice dev) {
        QueueFamilyIndices indices = new QueueFamilyIndices();
        try (MemoryStack stack = stackPush()) {
            IntBuffer queueFamilyCount = stack.ints(0);
            vkGetPhysicalDeviceQueueFamilyProperties(dev, queueFamilyCount, null);

            VkQueueFamilyProperties.Buffer queueFamilies =
                    VkQueueFamilyProperties.malloc(queueFamilyCount.get(0), stack);
            vkGetPhysicalDeviceQueueFamilyProperties(dev, queueFamilyCount, queueFamilies);

            for (int i = 0; i < queueFamilies.capacity(); i++) {
                if ((queueFamilies.get(i).queueFlags() & VK_QUEUE_GRAPHICS_BIT) != 0) {
                    indices.graphicsFamily = i;
                }

                IntBuffer presentSupport = stack.ints(0);
                vkGetPhysicalDeviceSurfaceSupportKHR(dev, i, surface, presentSupport);
                if (presentSupport.get(0) == VK_TRUE) {
                    indices.presentFamily = i;
                }

                if (indices.isComplete()) {
                    break;
                }
            }
        }
        return indices;
    }

    private void createLogicalDevice() {
        QueueFamilyIndices indices = findQueueFamilies(physicalDevice);

        try (MemoryStack stack = stackPush()) {
            Set<Integer> uniqueQueueFamilies = new HashSet<>();
            uniqueQueueFamilies.add(indices.graphicsFamily);
            uniqueQueueFamilies.add(indices.presentFamily);

            VkDeviceQueueCreateInfo.Buffer queueCreateInfos =
                    VkDeviceQueueCreateInfo.calloc(uniqueQueueFamilies.size(), stack);
            float[] queuePriority = {1.0f};
            int idx = 0;
            for (int queueFamily : uniqueQueueFamilies) {
                queueCreateInfos.get(idx)
                        .sType$Default()
                        .queueFamilyIndex(queueFamily)
                        .pQueuePriorities(stack.floats(queuePriority));
                idx++;
            }

            VkPhysicalDeviceFeatures deviceFeatures = VkPhysicalDeviceFeatures.calloc(stack);

            PointerBuffer ppEnabledExtensionNames = stack.mallocPointer(DEVICE_EXTENSIONS.size());
            for (String ext : DEVICE_EXTENSIONS) {
                ppEnabledExtensionNames.put(stack.UTF8(ext));
            }
            ppEnabledExtensionNames.flip();

            VkDeviceCreateInfo createInfo = VkDeviceCreateInfo.calloc(stack)
                    .sType$Default()
                    .pQueueCreateInfos(queueCreateInfos)
                    .pEnabledFeatures(deviceFeatures)
                    .ppEnabledExtensionNames(ppEnabledExtensionNames);

            PointerBuffer ppEnabledLayerNames = null;
            if (ENABLE_VALIDATION_LAYERS) {
                ppEnabledLayerNames = allocLayerBuffer(stack);
                createInfo.ppEnabledLayerNames(ppEnabledLayerNames);
            }

            PointerBuffer pDevice = stack.mallocPointer(1);
            int err = vkCreateDevice(physicalDevice, createInfo, null, pDevice);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create logical device: " + err);
            }

            device = new VkDevice(pDevice.get(0), physicalDevice, createInfo);

            graphicsQueueFamily = indices.graphicsFamily;
            presentQueueFamily = indices.presentFamily;

            PointerBuffer pQueue = stack.mallocPointer(1);
            vkGetDeviceQueue(device, graphicsQueueFamily, 0, pQueue);
            graphicsQueue = new VkQueue(pQueue.get(0), device);

            vkGetDeviceQueue(device, presentQueueFamily, 0, pQueue);
            presentQueue = new VkQueue(pQueue.get(0), device);
        }
    }

    private void createCommandPool() {
        try (MemoryStack stack = stackPush()) {
            VkCommandPoolCreateInfo poolInfo = VkCommandPoolCreateInfo.calloc(stack)
                    .sType$Default()
                    .flags(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT)
                    .queueFamilyIndex(graphicsQueueFamily);

            LongBuffer pCommandPool = stack.longs(0);
            int err = vkCreateCommandPool(device, poolInfo, null, pCommandPool);
            if (err != VK_SUCCESS) {
                throw new RuntimeException("Failed to create command pool: " + err);
            }
            commandPool = pCommandPool.get(0);
        }
    }

    public VkInstance getInstance() { return instance; }
    public VkPhysicalDevice getPhysicalDevice() { return physicalDevice; }
    public VkDevice getDevice() { return device; }
    public long getSurface() { return surface; }
    public VkQueue getGraphicsQueue() { return graphicsQueue; }
    public VkQueue getPresentQueue() { return presentQueue; }
    public int getGraphicsQueueFamily() { return graphicsQueueFamily; }
    public int getPresentQueueFamily() { return presentQueueFamily; }
    public long getCommandPool() { return commandPool; }
    public boolean isValidationEnabled() { return ENABLE_VALIDATION_LAYERS; }

    public void cleanup() {
        if (commandPool != 0) {
            vkDestroyCommandPool(device, commandPool, null);
        }
        if (device != null) {
            vkDestroyDevice(device, null);
        }
        if (surface != 0) {
            vkDestroySurfaceKHR(instance, surface, null);
        }
        if (debugMessenger != 0) {
            vkDestroyDebugUtilsMessengerEXT(instance, debugMessenger, null);
        }
        if (instance != null) {
            vkDestroyInstance(instance, null);
        }
    }

    private static class QueueFamilyIndices {
        Integer graphicsFamily = null;
        Integer presentFamily = null;

        boolean isComplete() {
            return graphicsFamily != null && presentFamily != null;
        }
    }
}
