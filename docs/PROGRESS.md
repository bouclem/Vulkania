# Vulkania - Progress Log

## Iteration 1: Project Foundation — Vulkan Window with Colored Triangle

**Date:** 2026-07-02

### Plan
- Build the absolute foundation: a working Vulkan window with a colored triangle rendered using LWJGL 3.4.0
- This unlocks all future features (voxel rendering, chunks, terrain, physics)

### Research Findings
- **LWJGL 3.4.0** (latest stable, Jan 2026) — provides Vulkan, GLFW, shaderc, STB, jemalloc bindings
- **JOML 1.10.6** — Java math library with Vulkan-specific support (Z range [0..1], Y-axis flip)
- **shaderc** — runtime GLSL→SPIR-V compilation via LWJGL bindings
- **Vulkan-Tutorial-Java** (Naitsirc98) — reference for Vulkan + LWJGL patterns
- **Voxel engine architecture**: chunk-based, greedy meshing, face culling, frustum culling
- **Game loop**: Input → Update (fixed timestep) → Render (interpolated)

### Files Created
- `settings.gradle` — Gradle project name
- `gradle.properties` — LWJGL/JOML versions
- `build.gradle` — Full Gradle build with LWJGL BOM, GLFW, shaderc, STB, jemalloc, Vulkan, JOML
- `src/main/resources/shaders/triangle.vert` — Vertex shader (hardcoded triangle positions + colors)
- `src/main/resources/shaders/triangle.frag` — Fragment shader (passes through vertex colors)
- `src/main/java/com/vulkania/engine/ShaderUtils.java` — shaderc GLSL→SPIR-V runtime compilation
- `src/main/java/com/vulkania/engine/Window.java` — GLFW window management (resize, input)
- `src/main/java/com/vulkania/engine/VulkanContext.java` — Instance, physical/logical device, queues, command pool, debug messenger
- `src/main/java/com/vulkania/engine/Swapchain.java` — Swap chain creation, image views, recreation
- `src/main/java/com/vulkania/engine/Pipeline.java` — Render pass, graphics pipeline, framebuffers
- `src/main/java/com/vulkania/engine/FrameData.java` — Per-frame command buffers + sync objects (2 frames in flight)
- `src/main/java/com/vulkania/renderer/VulkanRenderer.java` — Renderer orchestrator (acquire, record, submit, present)
- `src/main/java/com/vulkania/Vulkania.java` — Main entry point + game loop with FPS counter
- `docs/README.md` — Project documentation
- `docs/PROGRESS.md` — This file

### Architecture
```
com.vulkania/
├── Vulkania.java          # Main entry point, game loop
├── engine/
│   ├── Window.java        # GLFW window
│   ├── VulkanContext.java # Vulkan instance, device, queues
│   ├── Swapchain.java     # Swap chain + image views
│   ├── Pipeline.java      # Render pass + graphics pipeline + framebuffers
│   ├── FrameData.java     # Per-frame sync + command buffers
│   └── ShaderUtils.java   # GLSL→SPIR-V compilation
└── renderer/
    └── VulkanRenderer.java # Frame rendering orchestrator
```

### Status
- All source files created
- Awaiting build verification

### Next Iteration Should Tackle
1. Camera system (first-person, WASD movement, mouse look)
2. Vertex buffers + uniform buffers (MVP matrices)
3. 3D cube rendering (first step toward voxel blocks)
4. Simple chunk system (16x16x16 block grids)
