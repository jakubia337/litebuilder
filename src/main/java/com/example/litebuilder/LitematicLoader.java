package com.example.litebuilder;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class LitematicLoader {
    public record Entry(BlockPos pos, BlockState state) {}

    public static List<Entry> load(Path file, BlockPos origin) throws IOException {
        NbtCompound root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
        NbtCompound regions = root.getCompound("Regions");
        List<Entry> out = new ArrayList<>();

        for (String regionName : regions.getKeys()) {
            NbtCompound region = regions.getCompound(regionName);
            NbtCompound p = region.getCompound("Position");
            NbtCompound s = region.getCompound("Size");
            int sx = s.getInt("x"), sy = s.getInt("y"), sz = s.getInt("z");
            int ax = Math.abs(sx), ay = Math.abs(sy), az = Math.abs(sz);

            int minX = origin.getX() + p.getInt("x") + (sx < 0 ? sx + 1 : 0);
            int minY = origin.getY() + p.getInt("y") + (sy < 0 ? sy + 1 : 0);
            int minZ = origin.getZ() + p.getInt("z") + (sz < 0 ? sz + 1 : 0);

            NbtList paletteNbt = region.getList("BlockStatePalette", NbtElement.COMPOUND_TYPE);
            BlockState[] palette = new BlockState[paletteNbt.size()];
            for (int i = 0; i < palette.length; i++) palette[i] = parseState(paletteNbt.getCompound(i));

            long[] data = region.getLongArray("BlockStates");
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.length - 1));
            long mask = (1L << bits) - 1;

            for (int y = 0; y < ay; y++) {
                for (int z = 0; z < az; z++) {
                    for (int x = 0; x < ax; x++) {
                        long index = ((long) y * az + z) * ax + x;
                        int id = (int) readBits(data, index, bits, mask);
                        if (id >= palette.length) continue;
                        BlockState st = palette[id];
                        if (st.isAir()) continue;
                        out.add(new Entry(new BlockPos(minX + x, minY + y, minZ + z), st));
                    }
                }
            }
        }
        return out;
    }

    private static long readBits(long[] arr, long index, int bits, long mask) {
        long startOffset = index * bits;
        int startArr = (int) (startOffset >> 6);
        int endArr = (int) (((index + 1) * bits - 1) >> 6);
        int startBit = (int) (startOffset & 63L);
        if (startArr == endArr) {
            return (arr[startArr] >>> startBit) & mask;
        }
        int endOffset = 64 - startBit;
        return ((arr[startArr] >>> startBit) | (arr[endArr] << endOffset)) & mask;
    }

    private static BlockState parseState(NbtCompound tag) {
        Block block = Registries.BLOCK.get(Identifier.of(tag.getString("Name")));
        BlockState st = block.getDefaultState();
        if (tag.contains("Properties")) {
            NbtCompound props = tag.getCompound("Properties");
            for (String key : props.getKeys()) {
                Property<?> prop = block.getStateManager().getProperty(key);
                if (prop != null) st = apply(st, prop, props.getString(key));
            }
        }
        return st;
    }

    private static <T extends Comparable<T>> BlockState apply(BlockState st, Property<T> prop, String value) {
        return prop.parse(value).map(v -> st.with(prop, v)).orElse(st);
    }
              }
