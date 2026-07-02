package com.vulkania.engine;

import org.lwjgl.system.NativeResource;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.lwjgl.system.MemoryUtil.NULL;
import static org.lwjgl.util.shaderc.Shaderc.*;

public class ShaderUtils {

    public static SPIRV compileShaderFile(String shaderFile, ShaderKind shaderKind) {
        try {
            var url = ShaderUtils.class.getClassLoader().getResource(shaderFile);
            if (url == null) {
                throw new RuntimeException("Shader file not found: " + shaderFile);
            }
            String source = new String(Files.readAllBytes(Paths.get(url.toURI())));
            return compileShader(shaderFile, source, shaderKind);
        } catch (IOException | URISyntaxException e) {
            throw new RuntimeException("Failed to load shader file: " + shaderFile, e);
        }
    }

    public static SPIRV compileShader(String filename, String source, ShaderKind shaderKind) {
        long compiler = shaderc_compiler_initialize();
        if (compiler == NULL) {
            throw new RuntimeException("Failed to create shader compiler");
        }

        long result = shaderc_compile_into_spv(compiler, source, shaderKind.kind, filename, "main", NULL);
        if (result == NULL) {
            shaderc_compiler_release(compiler);
            throw new RuntimeException("Failed to compile shader " + filename + " into SPIR-V");
        }

        if (shaderc_result_get_compilation_status(result) != shaderc_compilation_status_success) {
            String error = shaderc_result_get_error_message(result);
            shaderc_result_release(result);
            shaderc_compiler_release(compiler);
            throw new RuntimeException("Failed to compile shader " + filename + " into SPIR-V:\n" + error);
        }

        ByteBuffer bytecode = shaderc_result_get_bytes(result);
        SPIRV spirv = new SPIRV(result, bytecode);

        shaderc_compiler_release(compiler);
        return spirv;
    }

    public enum ShaderKind {
        VERTEX_SHADER(shaderc_glsl_vertex_shader),
        FRAGMENT_SHADER(shaderc_glsl_fragment_shader),
        GEOMETRY_SHADER(shaderc_glsl_geometry_shader),
        COMPUTE_SHADER(shaderc_glsl_compute_shader);

        public final int kind;

        ShaderKind(int kind) {
            this.kind = kind;
        }
    }

    public static final class SPIRV implements NativeResource {
        private final long handle;
        private ByteBuffer bytecode;

        public SPIRV(long handle, ByteBuffer bytecode) {
            this.handle = handle;
            this.bytecode = bytecode;
        }

        public ByteBuffer bytecode() {
            return bytecode;
        }

        @Override
        public void free() {
            shaderc_result_release(handle);
            bytecode = null;
        }
    }
}
