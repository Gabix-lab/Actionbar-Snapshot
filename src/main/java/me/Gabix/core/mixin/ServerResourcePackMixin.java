package me.Gabix.core.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Szerver resource pack automatikus elfogadása.
 *
 * A launcher "quick play" (--server) móddal csatlakozik, és ilyenkor a
 * Minecraft minden belépésnél felkínálja a szerver resource packját, még akkor
 * is, ha a szerverlistán az "Engedélyezve" van beállítva: a közvetlen
 * csatlakozás mindig friss ServerInfo-t készít, aminek az alap beállítása
 * "Kérdezzen".
 *
 * Az onResourcePackSend eldönti, mit tegyen: engedélyezett -> azonnal elfogadja,
 * kérdezzen -> felugró ablak, letiltott -> elutasítja. Ezt a döntést itt
 * tereljük át: a "Kérdezzen" ágat "Engedélyezve"-re cseréljük, így nincs
 * felugró ablak. Aki a szerverlistán kifejezetten kikapcsolta a packot, annak
 * a döntését nem írjuk felül.
 */
@Mixin(ClientPlayNetworkHandler.class)
public class ServerResourcePackMixin {

    @Redirect(
            method = "onResourcePackSend",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ServerInfo;getResourcePackPolicy()Lnet/minecraft/client/network/ServerInfo$ResourcePackPolicy;"
            )
    )
    private ServerInfo.ResourcePackPolicy mvp$autoAcceptServerResourcePack(ServerInfo serverInfo) {
        var policy = serverInfo.getResourcePackPolicy();
        if (policy == ServerInfo.ResourcePackPolicy.DISABLED) {
            return policy;
        }
        return ServerInfo.ResourcePackPolicy.ENABLED;
    }
}
