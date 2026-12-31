package me.Gabix.badge.mixin;

import me.Gabix.badge.ModPlayerTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class PlayerEntityMixin {

    /**
     * Last decorated name and the name it was built from.
     *
     * <p>Every visible nametag calls {@code getDisplayName()} once per frame,
     * so the old code allocated a literal, a {@code String} join and a
     * {@code MutableText} for each mod user on every frame — visible garbage on
     * the render thread. The decorated name only changes when the underlying
     * name object changes, which is rare, so caching by identity removes the
     * allocation completely.</p>
     */
    @Unique
    private Text mvp$badgedSource;
    @Unique
    private Text mvp$badgedResult;

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void addIconToDisplayName(CallbackInfoReturnable<Text> cir) {
        PlayerEntity player = (PlayerEntity) (Object) this;

        Text originalName = cir.getReturnValue();
        if (originalName == null) return;

        if (originalName == mvp$badgedSource && mvp$badgedResult != null) {
            cir.setReturnValue(mvp$badgedResult);
            return;
        }

        if (!ModPlayerTracker.usesMod(player.getUuid(), player.getGameProfile().getName())) {
            return;
        }

        if (originalName.getString().contains("\uE111")) return;

        MutableText nameWithIcon = Text.literal("\uE111 ").append(originalName);
        mvp$badgedSource = originalName;
        mvp$badgedResult = nameWithIcon;
        cir.setReturnValue(nameWithIcon);
    }
}
