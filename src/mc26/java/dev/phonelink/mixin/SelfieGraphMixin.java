package dev.phonelink.mixin;

import dev.phonelink.media.Capture;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ChunkLoadingRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionOcclusionGraph.class)
public abstract class SelfieGraphMixin {
    @Unique
    private final LongOpenHashSet phonelink$arrived = new LongOpenHashSet();

    @Shadow
    public abstract void updateLoadedChunks(LongOpenHashSet added, LongOpenHashSet removed);

    @Shadow
    public abstract void updateEmptySections(LongOpenHashSet added, LongOpenHashSet removed);

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void phonelink$keepGraph(CameraRenderState camera, int fov, ChunkLoadingRenderState loading, CallbackInfo ci) {
        if (Capture.selfiePass) {
            this.updateLoadedChunks(loading.addedLoadedChunks, loading.removedLoadedChunks);
            this.updateEmptySections(loading.addedEmptySections, loading.removedEmptySections);
            this.phonelink$arrived.addAll(loading.loadedExpectedChunks);
            ci.cancel();
        } else {
            if (!this.phonelink$arrived.isEmpty()) {
                loading.loadedExpectedChunks.addAll(this.phonelink$arrived);
                this.phonelink$arrived.clear();
            }
        }
    }
}
