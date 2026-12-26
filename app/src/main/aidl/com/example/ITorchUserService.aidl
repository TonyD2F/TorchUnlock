package com.example;

interface ITorchUserService {
    /**
     * Required by Shizuku UserService lifecycle (maps to transaction 16777115).
     */
    void destroy() = 16777114;

    /**
     * Toggles the camera flash LED from inside Shizuku's privileged shell/root process.
     * Returns null on success, or a short error description on failure.
     */
    String setTorch(String cameraId, boolean enabled, int strengthLevel, boolean useStrength) = 1;

    /**
     * Lightweight probe verifying the privileged process can access media.camera.
     */
    String probeCameraService() = 2;
}
