# Vulkania

A Minecraft-from-scratch voxel game built with **Vulkan** and **Java** (LWJGL 3.4.0).

## Features (Planned)
- Vulkan rendering pipeline
- Procedural terrain generation (Perlin/Simplex noise)
- Chunk-based voxel world (16x16x16)
- Block placement and destruction
- First-person camera with WASD + mouse look
- Physics and collision detection
- Day/night cycle with dynamic lighting
- Volcanoes (thematic feature)
- Biome-based terrain variation
- Greedy meshing for optimized rendering
- Frustum culling

## Current Status
- **Iteration 1**: Vulkan window with colored triangle rendering

## Tech Stack
- **Language:** Java 17
- **Graphics API:** Vulkan 1.0+ (via LWJGL bindings)
- **Windowing:** GLFW
- **Math:** JOML 1.10.6
- **Shader Compilation:** shaderc (runtime GLSL→SPIR-V)
- **Build:** Gradle

## Building & Running

```bash
# Build
./gradlew build

# Run
./gradlew run
```

### Requirements
- Java 17+
- Vulkan drivers installed
- (Windows/Linux/macOS)

## Architecture
```
com.vulkania/
├── Vulkania.java          # Main entry point, game loop
├── engine/
│   ├── Window.java        # GLFW window management
│   ├── VulkanContext.java # Vulkan instance, device, queues
│   ├── Swapchain.java     # Swap chain + image views
│   ├── Pipeline.java      # Render pass + graphics pipeline
│   ├── FrameData.java     # Per-frame sync + command buffers
│   └── ShaderUtils.java   # GLSL→SPIR-V compilation
└── renderer/
    └── VulkanRenderer.java # Frame rendering orchestrator
```

## License
MIT
