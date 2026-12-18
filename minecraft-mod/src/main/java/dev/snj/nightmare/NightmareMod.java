package dev.snj.nightmare;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@Mod(NightmareMod.MOD_ID)
@EventBusSubscriber(modid = NightmareMod.MOD_ID, bus = EventBusSubscriber.Bus.FORGE)
public final class NightmareMod {
    public static final String MOD_ID = "snjhorror";
    private static final String ENTERED_TAG = "snjhorror_entered_room";

    public NightmareMod() { }

    /** New single-player saves begin inside the room; existing terrain is left untouched. */
    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null || server.isDedicatedServer()) return; // This experience is for single-player worlds.
        CompoundTag data = player.getPersistentData();
        if (data.getBoolean(ENTERED_TAG)) return;

        ServerLevel level = server.overworld();
        long seed = level.getSeed() ^ player.getUUID().getMostSignificantBits();
        int roomX = 4_000 + (int) Math.floorMod(seed, 12_000);
        int roomZ = 4_000 + (int) Math.floorMod(seed >>> 17, 12_000);
        int roomY = 280;
        boolean found = false;
        for (int attempt = 0; attempt < 128; attempt++) {
            int candidateX = roomX + attempt * 32;
            int candidateZ = roomZ + (attempt * 53) % 4_096;
            if (isEmptyRoomVolume(level, candidateX, roomY, candidateZ)) {
                roomX = candidateX;
                roomZ = candidateZ;
                found = true;
                break;
            }
        }
        if (!found) return;
        buildRoom(level, roomX, roomY, roomZ);

        data.putBoolean(ENTERED_TAG, true);
        player.teleportTo(level, roomX + 0.5, roomY + 2.0, roomZ + 0.5, player.getYRot(), 0.0f);
        player.sendMessage(new net.minecraft.network.chat.TextComponent("§8Комната закрылась. Воздух здесь уже был."), net.minecraft.Util.NIL_UUID);
    }

    private static boolean isEmptyRoomVolume(ServerLevel level, int x, int y, int z) {
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -1; dy <= 7; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    if (!level.isEmptyBlock(new BlockPos(x + dx, y + dy, z + dz))) return false;
                }
            }
        }
        return true;
    }

    private static void buildRoom(ServerLevel level, int x, int y, int z) {
        // Isolated high-altitude plot: deliberately away from spawn and ordinary explored terrain.
        // A sealed bedrock shell protects the existing save and makes the room physically closed.
        BlockState shell = Blocks.BEDROCK.defaultBlockState();
        BlockState wall = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState floor = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState ceiling = Blocks.GRAY_CONCRETE.defaultBlockState();

        // outer bedrock volume, 13 x 9 x 13
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -1; dy <= 7; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    boolean boundary = Math.abs(dx) == 6 || Math.abs(dz) == 6 || dy == -1 || dy == 7;
                    if (boundary) level.setBlock(new BlockPos(x + dx, y + dy, z + dz), shell, 3);
                }
            }
        }

        // Inner room surfaces are 9 x 5 x 9; no opening or door.
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                level.setBlock(new BlockPos(x + dx, y, z + dz), floor, 3);
                level.setBlock(new BlockPos(x + dx, y + 6, z + dz), ceiling, 3);
            }
        }
        for (int dy = 1; dy <= 5; dy++) {
            for (int i = -4; i <= 4; i++) {
                level.setBlock(new BlockPos(x + i, y + dy, z - 4), wall, 3);
                level.setBlock(new BlockPos(x + i, y + dy, z + 4), wall, 3);
                level.setBlock(new BlockPos(x - 4, y + dy, z + i), wall, 3);
                level.setBlock(new BlockPos(x + 4, y + dy, z + i), wall, 3);
            }
        }

        // Sparse, dim red "stains" in the concrete. They are blocks, not flashing lights.
        level.setBlock(new BlockPos(x - 4, y + 2, z - 1), Blocks.RED_TERRACOTTA.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x + 4, y + 3, z + 2), Blocks.RED_TERRACOTTA.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x + 1, y + 6, z - 2), Blocks.BLACKSTONE.defaultBlockState(), 3);

        // Remove hazards from the small interior volume without touching terrain beyond the shell.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = 1; dy <= 5; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = new BlockPos(x + dx, y + dy, z + dz);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // Low red points reveal only enough of the room to keep the darkness legible.
        level.setBlock(new BlockPos(x - 2, y + 1, z - 2), Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x + 2, y + 1, z + 2), Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
        // A solitary fixed seat makes the enclosure feel inhabited, not like a lobby.
        level.setBlock(new BlockPos(x, y + 1, z + 2), Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState(), 3);
    }
}
