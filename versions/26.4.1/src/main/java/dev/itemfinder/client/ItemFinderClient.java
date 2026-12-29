package dev.itemfinder.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public final class ItemFinderClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("itemfinder", "main"));
    private static KeyMapping openKey;
    private static final int BLOCKS_PER_TICK = 12288, MAX_RESULTS = 500;
    private static final List<Long> SCAN_CHUNKS = new ArrayList<>();
    private static final Set<Long> SCANNED_CHUNKS = new HashSet<>();
    private static final Map<String, SearchResult> RESULTS = new LinkedHashMap<>();
    private static String query = "";
    private static SearchFilter filter = SearchFilter.ALL;
    private static int scanCursor, activeBlockCursor, refreshTicks;
    private static long activeScanChunk = Long.MIN_VALUE;

    @Override public void onInitializeClient() {
        openKey = KeyBindingHelper.registerKeyMapping(new KeyMapping("key.itemfinder.open", InputConstants.Type.KEYBOARD, GLFW.GLFW_KEY_EQUAL, CATEGORY));
        ItemFinderWorldRenderer.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) client.setScreen(new ItemFinderScreen());
            if (client.level == null || client.player == null) { resetWorldState(); return; }
            if (query.isBlank()) return;
            refreshTicks++;
            if (refreshTicks % 40 == 1) refreshChunkQueue(client);
            scanNextLoadedChunks(client, BLOCKS_PER_TICK);
            if (filter != SearchFilter.BLOCKS && client.player.tickCount % 10 == 0) scanDroppedItems(client);
            pruneChangedBlockResults(client);
        });
    }

    static void setQuery(String value) {
        String next = value == null ? "" : value.trim();
        if (next.equals(query)) return;
        query = next; restartSearch();
    }
    static void setFilter(SearchFilter next) { if (next != null && next != filter) { filter = next; restartSearch(); } }
    static void rescan() { restartSearch(); }

    private static void restartSearch() {
        RESULTS.clear(); SCANNED_CHUNKS.clear(); SCAN_CHUNKS.clear();
        scanCursor = 0; activeBlockCursor = 0; activeScanChunk = Long.MIN_VALUE; refreshTicks = 0;
        Minecraft client = Minecraft.getInstance();
        if (!query.isBlank() && client.level != null && client.player != null) {
            refreshChunkQueue(client);
            if (filter != SearchFilter.BLOCKS) scanDroppedItems(client);
        }
    }
    private static void resetWorldState() {
        RESULTS.clear(); SCAN_CHUNKS.clear(); SCANNED_CHUNKS.clear();
        scanCursor = 0; activeBlockCursor = 0; activeScanChunk = Long.MIN_VALUE; refreshTicks = 0;
    }
    private static void refreshChunkQueue(Minecraft client) {
        if (client.level == null || client.player == null || filter == SearchFilter.ITEMS) return;
        int pcx = client.player.blockPosition().getX() >> 4, pcz = client.player.blockPosition().getZ() >> 4;
        int radius = Math.max(2, Math.min(6, client.options.renderDistance().get()));
        List<Long> next = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            long key = chunkKey(pcx + dx, pcz + dz);
            if (!SCANNED_CHUNKS.contains(key)) next.add(key);
        }
        next.sort(Comparator.comparingLong(key -> {
            int x = (int)(key >> 32), z = (int)(long)key;
            long dx = x - pcx, dz = z - pcz;
            return dx * dx + dz * dz;
        }));
        if (activeScanChunk != Long.MIN_VALUE && next.remove(activeScanChunk)) next.add(0, activeScanChunk);
        SCAN_CHUNKS.clear(); SCAN_CHUNKS.addAll(next); scanCursor = 0;
    }
    private static void scanNextLoadedChunks(Minecraft client, int budget) {
        if (client.level == null || client.player == null || filter == SearchFilter.ITEMS) return;
        int remaining = budget;
        while (remaining > 0 && scanCursor < SCAN_CHUNKS.size()) {
            long key = SCAN_CHUNKS.get(scanCursor);
            int cx = (int)(key >> 32), cz = (int)key;
            var level = client.level;
            int minY = level.getMinY(), height = level.getMaxY() - minY;
            if (height <= 0) { SCANNED_CHUNKS.add(key); scanCursor++; activeScanChunk = Long.MIN_VALUE; activeBlockCursor = 0; continue; }
            int probeY = Math.max(minY, Math.min(level.getMaxY() - 1, client.player.blockPosition().getY()));
            if (!level.hasChunkAt(new BlockPos((cx << 4) + 8, probeY, (cz << 4) + 8))) {
                scanCursor++; activeScanChunk = Long.MIN_VALUE; activeBlockCursor = 0; continue;
            }
            if (activeScanChunk != key) { activeScanChunk = key; activeBlockCursor = 0; }
            int total = 256 * height, slice = Math.min(remaining, total - activeBlockCursor);
            for (int i = 0; i < slice; i++) {
                int index = activeBlockCursor++;
                int lx = index / (16 * height), remainder = index % (16 * height);
                int lz = remainder / height, y = minY + remainder % height;
                BlockPos pos = new BlockPos((cx << 4) + lx, y, (cz << 4) + lz);
                BlockState state = level.getBlockState(pos);
                if (matchesBlock(state)) addResult("B:" + pos, new SearchResult(pos.immutable(), state.getBlock().getName().getString(), "BLOCK", -1));
            }
            remaining -= slice;
            if (activeBlockCursor >= total) { SCANNED_CHUNKS.add(key); scanCursor++; activeScanChunk = Long.MIN_VALUE; activeBlockCursor = 0; }
        }
    }
    private static boolean matchesBlock(BlockState state) {
        if (query.isBlank()) return false;
        String needle = normalize(query);
        return normalize(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()).contains(needle)
                || normalize(state.getBlock().getName().getString()).contains(needle);
    }
    private static void scanDroppedItems(Minecraft client) {
        if (client.level == null || filter == SearchFilter.BLOCKS || query.isBlank()) return;
        String needle = normalize(query);
        for (var entity : client.level.entitiesForRendering()) if (entity instanceof ItemEntity dropped) {
            var stack = dropped.getItem();
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), label = stack.getHoverName().getString();
            if (normalize(id).contains(needle) || normalize(label).contains(needle))
                addResult("I:" + dropped.getId(), new SearchResult(dropped.blockPosition().immutable(), label, "DROPPED ITEM", dropped.getId()));
        }
    }
    private static void pruneChangedBlockResults(Minecraft client) {
        if (client.level == null) return;
        RESULTS.entrySet().removeIf(e -> e.getValue().type().equals("BLOCK") && client.level.hasChunkAt(e.getValue().pos())
                && !matchesBlock(client.level.getBlockState(e.getValue().pos())));
    }
    private static void addResult(String key, SearchResult result) { if (!RESULTS.containsKey(key) && RESULTS.size() < MAX_RESULTS) RESULTS.put(key, result); }
    private static String normalize(String s) { return s.toLowerCase(Locale.ROOT).replace("_", "").replace(" ", "").replace("-", ""); }
    private static long chunkKey(int x, int z) { return ((long)x << 32) | (z & 0xffffffffL); }

    static List<SearchResult> results() {
        Minecraft c = Minecraft.getInstance(); List<SearchResult> out = new ArrayList<>(RESULTS.values());
        if (c.player != null) out.sort(Comparator.comparingDouble(r -> r.pos().distToCenterSqr(c.player.position())));
        return out;
    }
    static List<BlockPos> renderTargets() {
        List<BlockPos> out = new ArrayList<>(); Set<BlockPos> unique = new HashSet<>();
        for (SearchResult r : RESULTS.values()) if (unique.add(r.pos())) { out.add(r.pos()); if (out.size() >= 256) break; }
        return out;
    }
    static BlockPos radarTarget() { List<SearchResult> found = results(); return found.isEmpty() ? null : found.get(0).pos(); }
    static boolean isSearching() { return !query.isBlank() && !RESULTS.isEmpty(); }
    static String query() { return query; }
    static SearchFilter filter() { return filter; }
    static int resultCount() { return RESULTS.size(); }
    static int scannedChunks() { return SCANNED_CHUNKS.size(); }
    enum SearchFilter { ALL("ALL"), BLOCKS("BLOCKS"), ITEMS("DROPS"); final String label; SearchFilter(String s) { label=s; } String label(){return label;} }
    record SearchResult(BlockPos pos, String name, String type, int entityId) {}
}