package com.example.litebuilder;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

public class Builder {
    private static final double REACH = 4.5;
    private static final LinkedList<LitematicLoader.Entry> queue = new LinkedList<>();
    private static final Set<Item> reportedMissing = new HashSet<>();
    private static boolean running = false;
    private static int cooldown = 0;

    public static void start(List<LitematicLoader.Entry> entries) {
        queue.clear();
        reportedMissing.clear();
        entries.stream()
            .sorted(Comparator.comparingInt((LitematicLoader.Entry e) -> e.pos().getY())
                .thenComparingInt(e -> e.pos().getX())
                .thenComparingInt(e -> e.pos().getZ()))
            .forEach(queue::add);
        running = true;
    }

    public static void stop() { running = false; queue.clear(); }

    public static boolean isRunning() { return running; }

    public static int remaining() { return queue.size(); }

    private static void say(MinecraftClient mc, String msg) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("[LiteBuilder] " + msg), false);
    }

    public static void tick(MinecraftClient mc) {
        if (!running || mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (mc.currentScreen != null) return;
        if (queue.isEmpty()) {
            running = false;
            say(mc, "Gotowe!");
            return;
        }
        if (--cooldown > 0) return;

        ClientPlayerEntity player = mc.player;
        Vec3d eye = player.getEyePos();

        Iterator<LitematicLoader.Entry> it = queue.iterator();
        while (it.hasNext()) {
            LitematicLoader.Entry e = it.next();
            BlockState current = mc.world.getBlockState(e.pos());

            if (current.getBlock() == e.state().getBlock()) { it.remove(); continue; }
            if (eye.squaredDistanceTo(Vec3d.ofCenter(e.pos())) > REACH * REACH) continue;
            if (!current.isReplaceable()) continue;

            Item item = e.state().getBlock().asItem();
            if (!prepareItem(mc, item)) {
                if (reportedMissing.add(item)) say(mc, "Brakuje w ekwipunku: " + item.getName().getString());
                continue;
            }
            if (tryPlace(mc, e.pos())) {
                cooldown = 2;
                return;
            }
        }
    }

    private static boolean prepareItem(MinecraftClient mc, Item item) {
        ClientPlayerEntity player = mc.player;
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(item)) { inv.selectedSlot = i; return true; }
        }
        for (int i = 9; i < 36; i++) {
            if (inv.getStack(i).isOf(item)) {
                mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, i,
                    inv.selectedSlot, SlotActionType.SWAP, player);
                return inv.getStack(inv.selectedSlot).isOf(item);
            }
        }
        return false;
    }

    private static boolean tryPlace(MinecraftClient mc, BlockPos target) {
        for (Direction d : Direction.values()) {
            BlockPos n = target.offset(d);
            BlockState ns = mc.world.getBlockState(n);
            if (ns.isAir() || ns.isReplaceable() || !ns.getFluidState().isEmpty()) continue;
            if (ns.hasBlockEntity()) continue;

            Direction face = d.getOpposite();
            Vec3d hitPos = Vec3d.ofCenter(n).add(Vec3d.of(face.getVector()).multiply(0.5));
            BlockHitResult hit = new BlockHitResult(hitPos, face, n, false);
            ActionResult r = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            if (r.isAccepted()) {
                mc.player.swingHand(Hand.MAIN_HAND);
                return true;
            }
        }
        return false;
    }
            }
