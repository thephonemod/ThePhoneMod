package dev.thephonemoddev.mixin;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// glfwCreateWindow itself is left alone, Sodium hooks it
@Mixin(Window.class)
abstract class QuietWindow {
    @Redirect(method = "createGlfwWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwWindowHint(II)V", remap = false), require = 1)
    private static void quiet(int hint, int value) {
        GLFW.glfwWindowHint(hint, value);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, 0);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, 0);
    }
}
