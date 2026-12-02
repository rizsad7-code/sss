package com.example.autochicken;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.passive.ChickenEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;

public class AutoChickenClient implements ClientModInitializer {

    private static KeyBinding toggleKey;
    private boolean isEnabled = false;
    private int clickCooldown = 0;
    private ChickenEntity currentTarget = null;

    private static final double SCAN_RADIUS = 16.0;
    private static final double INTERACT_REACH = 3.0;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autochicken.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                "category.autochicken"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) {
                isEnabled = !isEnabled;
                if (client.player != null) {
                    client.player.sendMessage(
                            Text.literal("§6[AutoChicken] §fStatus: " + (isEnabled ? "§aAKTIF" : "§cNONAKTIF")),
                            true
                    );
                }
                if (!isEnabled) {
                    stopMoving(client);
                    currentTarget = null;
                }
            }

            if (!isEnabled || client.player == null || client.world == null || client.interactionManager == null) {
                return;
            }

            if (clickCooldown > 0) {
                clickCooldown--;
            }

            if (currentTarget == null || !currentTarget.isAlive() || currentTarget.isRemoved()
                    || client.player.squaredDistanceTo(currentTarget) > (SCAN_RADIUS * SCAN_RADIUS)) {
                currentTarget = findNearestChicken(client);
            }

            if (currentTarget == null) {
                stopMoving(client);
                return;
            }

            lookAtEntity(client, currentTarget);

            double distanceSq = client.player.squaredDistanceTo(currentTarget);

            if (distanceSq > (INTERACT_REACH * INTERACT_REACH)) {
                client.options.forwardKey.setPressed(true);
                if (client.player.horizontalCollision && client.player.isOnGround()) {
                    client.player.jump();
                }
            } else {
                stopMoving(client);

                if (clickCooldown == 0) {
                    EntityHitResult hitResult = new EntityHitResult(currentTarget);
                    client.interactionManager.interactEntityAtLocation(client.player, currentTarget, hitResult, Hand.MAIN_HAND);
                    client.interactionManager.interactEntity(client.player, currentTarget, Hand.MAIN_HAND);
                    client.player.swingHand(Hand.MAIN_HAND);

                    clickCooldown = 8;
                }
            }
        });
    }

    private ChickenEntity findNearestChicken(MinecraftClient client) {
        Box searchBox = client.player.getBoundingBox().expand(SCAN_RADIUS);
        List<ChickenEntity> chickens = client.world.getEntitiesByClass(
                ChickenEntity.class,
                searchBox,
                chicken -> chicken.isAlive() && !chicken.isRemoved()
        );

        return chickens.stream()
                .min(Comparator.comparingDouble(c -> client.player.squaredDistanceTo(c)))
                .orElse(null);
    }

    private void lookAtEntity(MinecraftClient client, ChickenEntity target) {
        Vec3d eyePos = client.player.getEyePos();
        Vec3d targetPos = target.getBoundingBox().getCenter();

        double diffX = targetPos.x - eyePos.x;
        double diffY = targetPos.y - eyePos.y;
        double diffZ = targetPos.z - eyePos.z;
        double diffXZ = Math.sqrt(diffX * diffX + diffZ * diffZ);

        float yaw = (float) (Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0F);
        float pitch = (float) (-Math.toDegrees(Math.atan2(diffY, diffXZ)));

        client.player.setYaw(MathHelper.wrapDegrees(yaw));
        client.player.setPitch(MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    private void stopMoving(MinecraftClient client) {
        if (client.options != null) {
            client.options.forwardKey.setPressed(false);
        }
    }
}
