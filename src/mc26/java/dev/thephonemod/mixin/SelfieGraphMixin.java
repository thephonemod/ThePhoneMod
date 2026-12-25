package dev.thephonemod.mixin;

import dev.thephonemod.media.Capture;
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
    private final LongOpenHashSet thephonemod$arrived = new LongOpenHashSet();

    @Shadow
    public abstract void updateLoadedChunks(LongOpenHashSet added, LongOpenHashSet removed);

    @Shadow
    public abstract void updateEmptySections(LongOpenHashSet added, LongOpenHashSet removed);

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void thephonemod$keepGraph(CameraRenderState camera, int fov, ChunkLoadingRenderState loading, CallbackInfo ci) {
        if (Capture.selfiePass) {
            this.updateLoadedChunks(loading.addedLoadedChunks, loading.removedLoadedChunks);
            this.updateEmptySections(loading.addedEmptySections, loading.removedEmptySections);
            this.thephonemod$arrived.addAll(loading.loadedExpectedChunks);
            ci.cancel();
        } else {
            if (!this.thephonemod$arrived.isEmpty()) {
                loading.loadedExpectedChunks.addAll(this.thephonemod$arrived);
                this.thephonemod$arrived.clear();
            }
        }
    }
}
