package com.vulkania.engine;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import static org.lwjgl.glfw.GLFW.*;

public class Camera {

    private final Vector3f position;
    private float yaw;
    private float pitch;

    private float fov = 60.0f;
    private float nearPlane = 0.1f;
    private float farPlane = 1000.0f;

    private float moveSpeed = 5.0f;
    private float mouseSensitivity = 0.1f;

    private final Vector3f front = new Vector3f();
    private final Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f);
    private final Vector3f right = new Vector3f();

    private float aspectRatio;

    private boolean firstMouse = true;
    private double lastMouseX;
    private double lastMouseY;

    public Camera(float aspectRatio) {
        this.position = new Vector3f(0.0f, 0.0f, 3.0f);
        this.yaw = -90.0f;
        this.pitch = 0.0f;
        this.aspectRatio = aspectRatio;
        updateVectors();
    }

    public void updateAspectRatio(float aspectRatio) {
        this.aspectRatio = aspectRatio;
    }

    public void processMouse(double xpos, double ypos) {
        if (firstMouse) {
            lastMouseX = xpos;
            lastMouseY = ypos;
            firstMouse = false;
            return;
        }

        float xoffset = (float) (xpos - lastMouseX);
        float yoffset = (float) (lastMouseY - ypos);

        lastMouseX = xpos;
        lastMouseY = ypos;

        xoffset *= mouseSensitivity;
        yoffset *= mouseSensitivity;

        yaw += xoffset;
        pitch += yoffset;

        if (pitch > 89.0f) pitch = 89.0f;
        if (pitch < -89.0f) pitch = -89.0f;

        updateVectors();
    }

    public void processKeyboard(Window window, float dt) {
        float velocity = moveSpeed * dt;

        if (window.isKeyPressed(GLFW_KEY_W)) {
            position.add(front.x * velocity, front.y * velocity, front.z * velocity);
        }
        if (window.isKeyPressed(GLFW_KEY_S)) {
            position.sub(front.x * velocity, front.y * velocity, front.z * velocity);
        }
        if (window.isKeyPressed(GLFW_KEY_A)) {
            position.sub(right.x * velocity, right.y * velocity, right.z * velocity);
        }
        if (window.isKeyPressed(GLFW_KEY_D)) {
            position.add(right.x * velocity, right.y * velocity, right.z * velocity);
        }
        if (window.isKeyPressed(GLFW_KEY_SPACE)) {
            position.add(0.0f, velocity, 0.0f);
        }
        if (window.isKeyPressed(GLFW_KEY_LEFT_SHIFT)) {
            position.sub(0.0f, velocity, 0.0f);
        }
    }

    private void updateVectors() {
        front.x = (float) (Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)));
        front.y = (float) Math.sin(Math.toRadians(pitch));
        front.z = (float) (Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)));
        front.normalize();

        right.set(front).cross(up).normalize();
    }

    public Matrix4f getViewMatrix() {
        return new Matrix4f().lookAt(
                position.x, position.y, position.z,
                position.x + front.x, position.y + front.y, position.z + front.z,
                up.x, up.y, up.z
        );
    }

    public Matrix4f getProjectionMatrix() {
        return new Matrix4f().perspective(
                (float) Math.toRadians(fov),
                aspectRatio,
                nearPlane,
                farPlane,
                true
        );
    }

    public Vector3f getPosition() { return position; }
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
    public float getFov() { return fov; }

    public void setFov(float fov) { this.fov = fov; }
    public void setMoveSpeed(float speed) { this.moveSpeed = speed; }
}
