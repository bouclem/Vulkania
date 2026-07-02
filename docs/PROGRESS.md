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
- Build successful (gradle compileJava passes)
- Git committed: d40cc4b

### Next Iteration Should Tackle
1. Camera system (first-person, WASD movement, mouse look)
2. Vertex buffers + uniform buffers (MVP matrices)
3. 3D cube rendering (first step toward voxel blocks)
4. Simple chunk system (16x16x16 block grids)

---

## Iteration 2: 3D Camera + Uniform Buffers + Cube Rendering

**Date:** 2026-07-02

### Plan
- Add first-person camera with WASD movement and mouse look
- Implement uniform buffers for MVP (model-view-projection) matrices
- Implement vertex buffers for 3D geometry
- Set up descriptor sets (layout, pool, sets) to bind UBOs to shaders
- Render a 3D colored cube instead of a 2D triangle
- This unlocks all future 3D rendering: voxel chunks, terrain, etc.

### Research Findings
- **Vulkan Tutorial (Java)**: Descriptor set layout + UBO pattern using JOML Matrix4f
  - UBO struct: 3x mat4 (model, view, proj) = 192 bytes = 48 floats
  - Persistent mapping: map once at creation, write every frame
  - One UBO per frame in flight (2 buffers for 2 frames)
- **JOML perspective()**: Last param `zZeroToOne=true` for Vulkan's [0,1] depth range
- **GLFW mouse look**: `glfwSetInputMode(GLFW_CURSOR_DISABLED)` + `glfwSetCursorPosCallback`
- **Vertex format**: position (vec3) + color (vec3) = 6 floats = 24 bytes per vertex
- **Staging buffer pattern**: Create host-visible staging buffer → copy to device-local buffer
- **Cube geometry**: 36 vertices (6 faces × 2 triangles × 3 vertices), each face a different color

### Files Created
- `src/main/java/com/vulkania/engine/Camera.java` — First-person camera (WASD + mouse, JOML matrices)
- `src/main/java/com/vulkania/engine/UniformBuffer.java` — UBO creation, persistent mapping, MVP update
- `src/main/java/com/vulkania/engine/VertexBuffer.java` — Vertex buffer with staging buffer copy, cube vertex data
- `src/main/java/com/vulkania/engine/DescriptorSetManager.java` — Descriptor set layout, pool, sets for UBO

### Files Modified
- `src/main/resources/shaders/triangle.vert` — Added UBO (MVP matrices) + vertex input (position + color)
- `src/main/java/com/vulkania/engine/Pipeline.java` — Added vertex input binding/attribute descriptions, descriptor set layout
- `src/main/java/com/vulkania/engine/Window.java` — Added mouse cursor callback, cursor disabling, mouse state tracking
- `src/main/java/com/vulkania/renderer/VulkanRenderer.java` — Added camera, UBO, vertex buffer, descriptor set management; binds them during rendering
- `src/main/java/com/vulkania/Vulkania.java` — Added camera input handling, delta time calculation

### Architecture (Updated)
```
com.vulkania/
├── Vulkania.java          # Main entry point, game loop, camera input, delta time
├── engine/
│   ├── Window.java        # GLFW window + mouse callback + cursor disabling
│   ├── Camera.java        # First-person camera (WASD + mouse look, JOML)
│   ├── VulkanContext.java # Vulkan instance, device, queues
│   ├── Swapchain.java     # Swap chain + image views
│   ├── Pipeline.java      # Render pass + graphics pipeline + vertex input + descriptor layout
│   ├── FrameData.java     # Per-frame sync + command buffers
│   ├── VertexBuffer.java  # Vertex buffer creation with staging buffer, cube data
│   ├── UniformBuffer.java # UBO with persistent mapping for MVP matrices
│   ├── DescriptorSetManager.java # Descriptor set layout, pool, sets
│   └── ShaderUtils.java   # GLSL→SPIR-V compilation
└── renderer/
    └── VulkanRenderer.java # Frame orchestrator with camera + UBO + vertex buffer
```

### Status
- Build successful (gradle compileJava passes)
- Camera, UBO, vertex buffer, descriptor sets all wired up
- 3D cube with per-face colors rendered through MVP pipeline
- First-person camera with WASD + mouse look controls

### What Was Learned
- LWJGL 3.4.0 PointerBuffer is in `org.lwjgl`, not `org.lwjgl.system`
- Vulkan struct Buffer chaining: keep Buffer reference, use `.get(0)` for element config
- Single-struct Vulkan create info objects use `VkSubmitInfo.calloc(stack)` not `.Buffer.calloc`
- JOML `perspective()` with `zZeroToOne=true` is required for Vulkan depth range
- Staging buffer pattern is essential for device-local vertex buffers

### Next Iteration Should Tackle
1. Index buffers for more efficient cube rendering (8 vertices + 36 indices instead of 36 vertices)
2. Depth buffer (depth attachment + depth testing) for proper 3D occlusion
3. Multiple cubes / grid of cubes (first step toward voxel chunks)
4. Simple chunk system (16x16x16 block grids with face culling)

---

## Iteration 3: Depth Buffer + Index Buffer

**Date:** 2026-07-02

### Plan
- Add depth buffer (depth image + view + attachment) for proper 3D occlusion
- Add index buffer for more efficient cube rendering (24 vertices + 36 indices vs 36 duplicated vertices)
- Enable depth testing in the graphics pipeline
- This is essential before rendering multiple cubes/voxels

### Research Findings
- **Depth buffer format**: VK_FORMAT_D32_SFLOAT most commonly supported, fallback to D24_UNORM_S8_UINT
- **Depth attachment in render pass**: 2nd attachment with loadOp=CLEAR, storeOp=DONT_CARE, finalLayout=DEPTH_STENCIL_ATTACHMENT_OPTIMAL
- **Depth clear value**: 1.0f (furthest depth in Vulkan's [0,1] range)
- **Pipeline depth state**: depthTestEnable=true, depthWriteEnable=true, depthCompareOp=LESS
- **Subpass dependency**: Must include EARLY_FRAGMENT_TESTS + LATE_FRAGMENT_TESTS stages for depth
- **Index buffer**: Uses staging buffer pattern same as vertex buffer, bound with vkCmdBindIndexBuffer
- **vkCmdDrawIndexed**: Replaces vkCmdDraw, uses index buffer for vertex lookup
- **pDepthStencilAttachment**: Expects single VkAttachmentReference, not Buffer (use .get(0))

### Files Created
- `src/main/java/com/vulkania/engine/DepthBuffer.java` — Depth image, memory, view, format selection
- `src/main/java/com/vulkania/engine/IndexBuffer.java` — Index buffer with staging buffer, cube indices

### Files Modified
- `src/main/java/com/vulkania/engine/Pipeline.java` — Depth attachment in render pass, depth stencil state in pipeline, depth image view in framebuffers
- `src/main/java/com/vulkania/engine/VertexBuffer.java` — Cube vertices changed to 24 unique (4 per face) for index buffer use
- `src/main/java/com/vulkania/renderer/VulkanRenderer.java` — Index buffer creation, depth clear value, vkCmdBindIndexBuffer + vkCmdDrawIndexed

### Status
- Build successful (gradle compileJava passes)
- Depth buffer with proper depth testing enabled
- Index buffer for efficient cube rendering
- 24 vertices + 36 indices instead of 36 duplicated vertices

### What Was Learned
- `pDepthStencilAttachment` takes a single `VkAttachmentReference`, not a Buffer — use `.get(0)`
- Depth clear value must be 1.0f (furthest) in Vulkan's [0,1] depth range
- Subpass dependencies must include depth-related pipeline stages (EARLY/LATE_FRAGMENT_TESTS)
- Index buffer pattern is identical to vertex buffer: staging → device-local copy

### Next Iteration Should Tackle
1. Multiple cubes / grid of cubes (instanced rendering or multiple draw calls)
2. Simple chunk system (16x16x16 block grids)
3. Face culling (only render visible block faces)
4. Texture loading and mapping (STB image → Vulkan image)
