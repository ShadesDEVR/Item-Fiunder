package dev.itemfinder.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

public final class ItemFinderClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("itemfinder","main"));
    private static KeyMapping openKey;
    private static final int BLOCKS_PER_TICK=12288, MAX_RESULTS=1000;
    private static final List<Long> SCAN_CHUNKS=new ArrayList<>();
    private static final Set<Long> SCANNED_CHUNKS=new HashSet<>();
    private static final Map<String,SearchResult> RESULTS=new LinkedHashMap<>();
    private static final Set<String> SELECTED=new HashSet<>();
    private static String query="";
    private static SearchFilter filter=SearchFilter.ALL;
    private static boolean selectionMode=false,highlightsEnabled=true;
    private static final int[] OUTLINE_COLORS={0x20D6C7,0xFF5A36,0xFFE04B,0xB56CFF,0x50E36B,0xFFFFFF};
    private static final String[] OUTLINE_COLOR_NAMES={"CYAN","ORANGE","YELLOW","PURPLE","GREEN","WHITE"};
    private static int outlineColorIndex=0;
    private static int scanCursor,activeBlockCursor,refreshTicks;
    private static long activeScanChunk=Long.MIN_VALUE;

    @Override public void onInitializeClient(){
        openKey=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.itemfinder.open",InputConstants.Type.KEYBOARD,61,CATEGORY));
        ItemFinderWorldRenderer.register();
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(openKey.consumeClick())client.gui.setScreen(new ItemFinderScreen());
            if(client.level==null||client.player==null){resetWorldState();return;}
            if(query.isBlank()&&filter!=SearchFilter.ENTITIES)return;
            refreshTicks++;
            if(filter!=SearchFilter.ITEMS&&filter!=SearchFilter.ENTITIES){
                if(refreshTicks%40==1)refreshChunkQueue(client);
                scanNextLoadedChunks(client,BLOCKS_PER_TICK);
            }
            if(client.player.tickCount%10==0){
                if(filter!=SearchFilter.BLOCKS&&!query.isBlank())scanDroppedItems(client);
                if(filter==SearchFilter.ALL||filter==SearchFilter.ENTITIES)scanEntities(client);
            }
            pruneChangedBlockResults(client);
        });
    }
    static void setQuery(String value){
        String next=value==null?"":value.trim();
        if(next.equals(query))return;
        query=next;restartSearch();
    }
    static void setFilter(SearchFilter next){if(next!=null&&next!=filter){filter=next;restartSearch();}}
    static void rescan(){restartSearch();}
    private static void restartSearch(){
        RESULTS.clear();SELECTED.clear();selectionMode=false;SCANNED_CHUNKS.clear();SCAN_CHUNKS.clear();
        scanCursor=0;activeBlockCursor=0;activeScanChunk=Long.MIN_VALUE;refreshTicks=0;
        Minecraft c=Minecraft.getInstance();
        if(c.level==null||c.player==null)return;
        if(filter!=SearchFilter.ITEMS&&filter!=SearchFilter.ENTITIES)refreshChunkQueue(c);
        if(filter!=SearchFilter.BLOCKS&&!query.isBlank())scanDroppedItems(c);
        if(filter==SearchFilter.ALL||filter==SearchFilter.ENTITIES)scanEntities(c);
    }
    private static void resetWorldState(){
        RESULTS.clear();SELECTED.clear();selectionMode=false;SCAN_CHUNKS.clear();SCANNED_CHUNKS.clear();
        scanCursor=0;activeBlockCursor=0;activeScanChunk=Long.MIN_VALUE;refreshTicks=0;
    }
    private static void refreshChunkQueue(Minecraft c){
        if(c.level==null||c.player==null||filter==SearchFilter.ITEMS||filter==SearchFilter.ENTITIES)return;
        int pcx=c.player.blockPosition().getX()>>4,pcz=c.player.blockPosition().getZ()>>4;
        int radius=Math.max(2,Math.min(6,c.options.renderDistance().get()));
        List<Long> next=new ArrayList<>();
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            long k=chunkKey(pcx+dx,pcz+dz);if(!SCANNED_CHUNKS.contains(k))next.add(k);
        }
        next.sort(Comparator.comparingLong(k->{int x=(int)(k>>32),z=(int)(long)k;long dx=x-pcx,dz=z-pcz;return dx*dx+dz*dz;}));
        if(activeScanChunk!=Long.MIN_VALUE&&next.remove(activeScanChunk))next.add(0,activeScanChunk);
        SCAN_CHUNKS.clear();SCAN_CHUNKS.addAll(next);scanCursor=0;
    }
    private static void scanNextLoadedChunks(Minecraft c,int budget){
        if(c.level==null||c.player==null||filter==SearchFilter.ITEMS||filter==SearchFilter.ENTITIES)return;
        int remaining=budget;
        while(remaining>0&&scanCursor<SCAN_CHUNKS.size()){
            long k=SCAN_CHUNKS.get(scanCursor);int cx=(int)(k>>32),cz=(int)k;var level=c.level;
            int minY=level.getMinY(),height=level.getMaxY()-minY;
            if(height<=0){SCANNED_CHUNKS.add(k);scanCursor++;activeScanChunk=Long.MIN_VALUE;activeBlockCursor=0;continue;}
            int probeY=Math.max(minY,Math.min(level.getMaxY()-1,c.player.blockPosition().getY()));
            if(!level.hasChunkAt(new BlockPos((cx<<4)+8,probeY,(cz<<4)+8))){
                scanCursor++;activeScanChunk=Long.MIN_VALUE;activeBlockCursor=0;continue;
            }
            if(activeScanChunk!=k){activeScanChunk=k;activeBlockCursor=0;}
            int total=256*height,slice=Math.min(remaining,total-activeBlockCursor);
            for(int i=0;i<slice;i++){
                int index=activeBlockCursor++,lx=index/(16*height),rem=index%(16*height);
                int lz=rem/height,y=minY+rem%height;BlockPos p=new BlockPos((cx<<4)+lx,y,(cz<<4)+lz);
                BlockState state=level.getBlockState(p);
                if(matchesBlock(state))addResult("B:"+p,new SearchResult(p.immutable(),state.getBlock().getName().getString(),"BLOCK",-1,OUTLINE_COLORS[outlineColorIndex]));
            }
            remaining-=slice;
            if(activeBlockCursor>=total){SCANNED_CHUNKS.add(k);scanCursor++;activeScanChunk=Long.MIN_VALUE;activeBlockCursor=0;}
        }
    }
    private static boolean matchesBlock(BlockState s){
        if(query.isBlank())return false;
        return matchesQuery(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath())
            ||matchesQuery(s.getBlock().getName().getString());
    }
    private static void scanDroppedItems(Minecraft c){
        if(c.level==null||filter==SearchFilter.BLOCKS||filter==SearchFilter.ENTITIES||query.isBlank())return;
        Set<Integer> active=new HashSet<>();
        for(Entity e:c.level.entitiesForRendering())if(e instanceof ItemEntity item){
            var stack=item.getItem();if(stack.isEmpty())continue;
            String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(),label=stack.getHoverName().getString();
            if(matchesQuery(id)||matchesQuery(label)){
                active.add(item.getId());
                putEntityResult("I:"+item.getId(),new SearchResult(item.blockPosition().immutable(),label,"DROPPED ITEM",item.getId(),OUTLINE_COLORS[outlineColorIndex]));
            }
        }
        RESULTS.entrySet().removeIf(e->e.getValue().type().equals("DROPPED ITEM")&&!active.contains(e.getValue().entityId()));
    }
    private static void scanEntities(Minecraft c){
        if(c.level==null||filter==SearchFilter.BLOCKS||filter==SearchFilter.ITEMS)return;
        if(query.isBlank()&&filter!=SearchFilter.ENTITIES)return;
        Set<Integer> active=new HashSet<>();
        for(Entity e:c.level.entitiesForRendering()){
            if(e==c.player||e instanceof Player||e instanceof ItemEntity)continue;
            String id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(),label=e.getName().getString();
            if(query.isBlank()||matchesEntityQuery(e,id,label)){
                active.add(e.getId());
                putEntityResult("E:"+e.getId(),new SearchResult(e.blockPosition().immutable(),label,"ENTITY",e.getId(),variantColor(e)));
            }
        }
        RESULTS.entrySet().removeIf(e->e.getValue().type().equals("ENTITY")&&!active.contains(e.getValue().entityId()));
    }

    private static boolean matchesEntityQuery(Entity entity,String id,String label){
        String variant=variantName(entity);
        for(String term:query.split("[,;]")){
            String needle=normalize(term);
            if(needle.isEmpty())continue;
            if(normalize(id).contains(needle)||normalize(label).contains(needle))return true;
            String species=normalize(id);
            if(needle.contains(species)){
                String requested=needle.replace(species,"");
                if(requested.isEmpty()||variantMatches(variant,requested))return true;
            }
            String named=normalize(label);
            if(!named.isEmpty()&&needle.contains(named)){
                String requested=needle.replace(named,"");
                if(requested.isEmpty()||variantMatches(variant,requested))return true;
            }
        }
        return false;
    }
    private static boolean variantMatches(String variant,String requested){
        String v=normalize(variant);
        if(v.isEmpty())return false;
        if(v.equals(requested)||v.contains(requested)||requested.contains(v))return true;
        if(v.equals("lucy")&&requested.equals("pink"))return true;
        if(v.equals("wild")&&requested.equals("brown"))return true;
        return false;
    }
    private static String variantName(Entity entity){
        // Different mobs expose their visual color through different getters. Do not
        // stop at a non-color variant (for example a biome/temperature variant).
        String fallback="";
        for(String methodName:new String[]{"getVariant","getColor","getDyeColor","getPattern"}){
            try{
                java.lang.reflect.Method method=null;
                try{method=entity.getClass().getMethod(methodName);}
                catch(NoSuchMethodException missing){
                    Class<?> type=entity.getClass();
                    while(type!=null&&method==null){
                        try{method=type.getDeclaredMethod(methodName);}
                        catch(NoSuchMethodException ignored){type=type.getSuperclass();}
                    }
                }
                if(method==null)continue;
                method.setAccessible(true);
                Object value=method.invoke(entity);
                if(value==null)continue;
                String candidate="";
                try{
                    var serialized=value.getClass().getMethod("getSerializedName");
                    Object name=serialized.invoke(value);
                    if(name!=null)candidate=name.toString();
                }catch(ReflectiveOperationException|RuntimeException ignored){}
                if(candidate.isBlank()){
                    try{
                        var name=value.getClass().getMethod("getName");
                        Object result=name.invoke(value);
                        if(result!=null)candidate=result.toString();
                    }catch(ReflectiveOperationException|RuntimeException ignored){}
                }
                if(candidate.isBlank())candidate=value.toString();
                candidate=normalize(candidate);
                if(fallback.isEmpty())fallback=candidate;
                if(isKnownColor(candidate))return candidate;
            }catch(ReflectiveOperationException|RuntimeException ignored){}
        }
        return fallback;
    }
    private static boolean isKnownColor(String value){
        for(String color:new String[]{"blue","pink","lucy","cyan","gold","yellow","wild","brown",
                "white","black","red","green","gray","grey","purple","magenta","orange"})
            if(value.equals(color)||value.endsWith(color))return true;
        return false;
    }
    private static int variantColor(Entity entity){
        String v=variantName(entity);
        if(v.contains("blue"))return 0xFF368CFF;
        if(v.contains("lucy")||v.contains("pink"))return 0xFFFF82C8;
        if(v.contains("cyan"))return 0xFF38E4E8;
        if(v.contains("gold")||v.contains("yellow"))return 0xFFFFD34E;
        if(v.contains("wild")||v.contains("brown"))return 0xFFB77A45;
        if(v.contains("white"))return 0xFFF4F4F4;
        if(v.contains("black"))return 0xFF34343B;
        if(v.contains("red"))return 0xFFFF4545;
        if(v.contains("green"))return 0xFF54D66B;
        if(v.contains("gray")||v.contains("grey"))return 0xFF9AA3AD;
        if(v.contains("purple")||v.contains("magenta"))return 0xFFB56CFF;
        if(v.contains("orange"))return 0xFFFF9638;
        return OUTLINE_COLORS[outlineColorIndex];
    }
    static int entityColor(Entity entity){return variantColor(entity);}
    static List<String> suggestions(){
        List<String> all=List.of("Blue Axolotl","Pink Axolotl","Cyan Axolotl","Gold Axolotl","Wild Axolotl",
            "Axolotl","Blue Sheep","Pink Sheep","White Sheep","Black Sheep","Brown Sheep","Blue Wolf",
            "Black Cat","White Cat","Zombie","Skeleton","Creeper","Enderman","Villager","Diamond",
            "Emerald","Ancient Debris","Chest","Barrel");
        if(query.isBlank())return all.subList(0,2);
        String[] terms=query.split("[,;]");
        String q=normalize(terms[terms.length-1]);
        if(q.isEmpty())return all.subList(0,2);
        return all.stream().filter(v->{
            String candidate=normalize(v);
            return candidate.contains(q)||q.contains(candidate)
                ||(candidate.endsWith("axolotl")&&q.contains("axo"))
                ||(candidate.endsWith("sheep")&&q.contains("she"));
        }).limit(2).toList();
    }
    static void chooseSuggestion(String value){setQuery(value);}
    private static void putEntityResult(String key,SearchResult value){
        if(RESULTS.containsKey(key)||RESULTS.size()<MAX_RESULTS)RESULTS.put(key,value);
    }
    private static void pruneChangedBlockResults(Minecraft c){
        if(c.level==null)return;
        RESULTS.entrySet().removeIf(e->e.getValue().type().equals("BLOCK")&&c.level.hasChunkAt(e.getValue().pos())
            &&!matchesBlock(c.level.getBlockState(e.getValue().pos())));
    }
    private static void addResult(String key,SearchResult r){if(!RESULTS.containsKey(key)&&RESULTS.size()<MAX_RESULTS)RESULTS.put(key,r);}
    private static boolean matchesQuery(String candidate){
        for(String term:query.split("[,;]")){
            String needle=normalize(term);
            if(!needle.isEmpty()&&normalize(candidate).contains(needle))return true;
        }
        return false;
    }
    static void clearSearch(){setQuery("");}
    static void cycleOutlineColor(){outlineColorIndex=(outlineColorIndex+1)%OUTLINE_COLORS.length;}
    static String outlineColorName(){return OUTLINE_COLOR_NAMES[outlineColorIndex];}
    static float outlineRed(){return ((OUTLINE_COLORS[outlineColorIndex]>>16)&255)/255.0f;}
    static float outlineGreen(){return ((OUTLINE_COLORS[outlineColorIndex]>>8)&255)/255.0f;}
    static float outlineBlue(){return (OUTLINE_COLORS[outlineColorIndex]&255)/255.0f;}
    private static String normalize(String s){return s.toLowerCase(Locale.ROOT).replace("_","").replace(" ","").replace("-","");}
    private static long chunkKey(int x,int z){return((long)x<<32)|(z&0xffffffffL);}
    static List<SearchResult> results(){
        Minecraft c=Minecraft.getInstance();List<SearchResult> out=new ArrayList<>(RESULTS.values());
        if(c.player!=null)out.sort(Comparator.comparingDouble(r->r.pos().distToCenterSqr(c.player.position())));
        return out;
    }
    static String key(SearchResult r){return r.type().equals("BLOCK")?"B:"+r.pos():r.type().equals("ENTITY")?"E:"+r.entityId():"I:"+r.entityId();}
    static void toggleSelection(SearchResult r){
        if(!selectionMode){selectionMode=true;SELECTED.clear();}
        String k=key(r);if(!SELECTED.add(k))SELECTED.remove(k);
    }
    static void selectAll(){selectionMode=true;SELECTED.clear();for(String k:RESULTS.keySet())SELECTED.add(k);}
    static void clearSelection(){selectionMode=true;SELECTED.clear();}
    static boolean isSelected(SearchResult r){return SELECTED.contains(key(r));}
    static boolean selectionMode(){return selectionMode;}
    static int selectedCount(){return SELECTED.size();}
    static boolean highlightsEnabled(){return highlightsEnabled;}
    static void toggleHighlights(){highlightsEnabled=!highlightsEnabled;}
    private static boolean shouldHighlight(String k){return highlightsEnabled&&(!selectionMode||SELECTED.contains(k));}
    static List<BlockPos> renderTargets(){
        List<BlockPos> out=new ArrayList<>();Set<BlockPos> unique=new HashSet<>();
        for(var e:RESULTS.entrySet()){SearchResult r=e.getValue();
            if(r.type().equals("BLOCK")&&shouldHighlight(e.getKey())&&unique.add(r.pos())){out.add(r.pos());if(out.size()>=256)break;}
        }return out;
    }
    static List<Entity> renderEntityTargets(){
        Minecraft c=Minecraft.getInstance();List<Entity> out=new ArrayList<>();if(c.level==null)return out;
        Set<Integer> ids=new HashSet<>();
        for(var e:RESULTS.entrySet()){SearchResult r=e.getValue();
            if((r.type().equals("ENTITY")||r.type().equals("DROPPED ITEM"))&&shouldHighlight(e.getKey()))ids.add(r.entityId());
        }
        for(Entity e:c.level.entitiesForRendering())if(ids.contains(e.getId()))out.add(e);
        return out;
    }
    static BlockPos radarTarget(){for(SearchResult r:results())if(r.type().equals("BLOCK")&&shouldHighlight(key(r)))return r.pos();return null;}
    static boolean isSearching(){return highlightsEnabled&&!RESULTS.isEmpty();}
    static String query(){return query;}
    static SearchFilter filter(){return filter;}
    static int resultCount(){return RESULTS.size();}
    static int scannedChunks(){return SCANNED_CHUNKS.size();}
    enum SearchFilter{
        ALL("ALL"),BLOCKS("BLOCKS"),ITEMS("DROPS"),ENTITIES("ENTITIES");
        private final String label;SearchFilter(String s){label=s;}String label(){return label;}
    }
    record SearchResult(BlockPos pos,String name,String type,int entityId,int color){}
}