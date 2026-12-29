package dev.itemfinder.client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import java.util.List;
public final class ItemFinderScreen extends Screen{
    private static final int PW=500,PH=420,RH=25;
    private EditBox searchBox;private int px,py,scroll;
    public ItemFinderScreen(){super(Component.literal("Item Finder"));}
    @Override protected void init(){
        px=Math.max(12,(width-Math.min(PW,width-24))/2);py=Math.max(12,(height-Math.min(PH,height-24))/2);
        int w=Math.min(PW,width-24);
        searchBox=new EditBox(font,px+18,py+59,w-132,22,Component.literal("Search"));
        searchBox.setMaxLength(80);searchBox.setHint(Component.literal("Search multiple names with commas: diamond, zombie, chest..."));
        searchBox.setValue(ItemFinderClient.query());searchBox.setResponder(ItemFinderClient::setQuery);
        addRenderableWidget(searchBox);setFocused(searchBox);searchBox.setFocused(true);
    }
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int c){g.text(font,s,x,y,c);}
    private void button(GuiGraphicsExtractor g,String s,int x,int y,int w,int h,int color){
        g.fill(x,y,x+w,y+h,color);text(g,s,x+(w-font.width(s))/2,y+8,0xFFEAF7FF);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g){
        int w=Math.min(PW,width-24),h=Math.min(PH,height-24),x=px,y=py;
        g.fill(0,0,width,height,0x99040A13);g.fill(x,y,x+w,y+h,0xF0121D2C);
        g.fill(x,y,x+w,y+4,0xFF20D6C7);g.fill(x,y+4,x+w,y+5,0xFF2D4258);
        text(g,"ITEM FINDER",x+18,y+15,0xFFFFFFFF);
        text(g,"Search blocks, drops and entities · Separate names with commas",x+18,y+31,0xFF8EA8C2);
        text(g,"DEFAULT KEY:  =   ·   Rebind in Options > Controls",x+18,y+45,0xFF6E849C);
        int rx=x+w-104;g.fill(rx,y+58,rx+86,y+82,0xFF244054);text(g,"RESCAN",rx+21,y+66,0xFFBDFBF3);
        List<String> hints=ItemFinderClient.suggestions();
        text(g,"SUGGESTIONS",x+18,y+85,0xFF6F8DA7);
        int suggestionWidth=Math.max(48,(w-140)/2);
        for(int i=0;i<hints.size();i++){int sx=x+112+i*(suggestionWidth+8);g.fill(sx,y+81,sx+suggestionWidth,y+105,0xFF20394C);
            String hint=hints.get(i);while(!hint.isEmpty()&&font.width(hint)>suggestionWidth-12)hint=hint.substring(0,hint.length()-1);
            text(g,hint,sx+6,y+88,0xFFBDFBF3);}
        String[] tabs={"ALL","BLOCKS","DROPS","ENTITIES"};
        for(int i=0;i<4;i++){int tx=x+18+i*90;boolean active=ItemFinderClient.filter().label().equals(tabs[i]);
            g.fill(tx,y+112,tx+82,y+134,active?0xFF176B6A:0xFF1B2B3C);text(g,tabs[i],tx+22,y+119,active?0xFFFFFFFF:0xFF91A8BD);}
        button(g,"SELECT ALL",x+18,y+139,80,24,0xFF244054);
        button(g,"CLEAR SEL",x+104,y+139,78,24,0xFF244054);
        button(g,"CLEAR SEARCH",x+188,y+139,92,24,0xFF5B3943);
        button(g,ItemFinderClient.highlightsEnabled()?"HIGHLIGHTS ON":"HIGHLIGHTS OFF",x+286,y+139,106,24,
            ItemFinderClient.highlightsEnabled()?0xFF176B6A:0xFF5B3943);
        button(g,"COLOR: "+ItemFinderClient.outlineColorName(),x+398,y+139,84,24,0xFF244054);
        text(g,"QUICK CATALOG",x+20,y+176,0xFF7F9AB4);
        button(g,"ORES",x+112,y+170,66,24,0xFF244054);
        button(g,"STORAGE",x+183,y+170,76,24,0xFF244054);
        button(g,"REDSTONE",x+264,y+170,82,24,0xFF244054);
        button(g,"MOBS",x+351,y+170,62,24,0xFF244054);
        button(g,"ANIMALS",x+418,y+170,64,24,0xFF244054);
        g.fill(x+18,y+200,x+w-18,y+201,0xFF304357);
        text(g,"MATCHES",x+20,y+207,0xFF7F9AB4);text(g,"COORDINATES",x+w-160,y+207,0xFF7F9AB4);
        List<ItemFinderClient.SearchResult> rs=ItemFinderClient.results();
        int top=y+223,visible=Math.min(6,Math.max(0,(h-263)/RH));
        if(rs.isEmpty()){
            String status=ItemFinderClient.filter()==ItemFinderClient.SearchFilter.ENTITIES
                ?"Showing loaded mobs and entities. Search a name to filter."
                :"Type a name to search. Try cow, zombie, diamond, or chest.";
            text(g,status,x+24,top+28,0xFF9AB0C6);
            text(g,"Only client-loaded nearby entities and chunks are searched.",x+24,top+46,0xFF637D96);
        }else for(int i=0;i<visible&&i+scroll<rs.size();i++){
            var r=rs.get(i+scroll);int ry=top+i*RH;
            boolean active=ItemFinderClient.selectionMode()?ItemFinderClient.isSelected(r):true;
            g.fill(x+18,ry,x+w-18,ry+RH-2,0xFF192A3A);
            g.fill(x+22,ry+8,x+33,ry+19,active?0xFF20D6C7:0xFF42566B);
            if(active)text(g,"✓",x+23,ry+7,0xFF071A22);
            text(g,r.name(),x+42,ry+5,0xFFF1F6FC);text(g,r.type(),x+42,ry+16,0xFF7894AE);
            BlockPos p=r.pos();text(g,p.getX()+"  "+p.getY()+"  "+p.getZ(),x+w-160,ry+9,0xFFBDFBF3);
        }
        int fy=y+h-26;g.fill(x+18,fy-7,x+w-18,fy-6,0xFF304357);
        text(g,ItemFinderClient.resultCount()+" results · "+ItemFinderClient.scannedChunks()+" chunks scanned",x+18,fy,0xFF7894AE);
        text(g,"Click rows to select multiple · ESC closes",x+w-250,fy,0xFF7894AE);
        super.extractRenderState(g);
    }
    @Override public boolean mouseClicked(MouseButtonEvent click,boolean doubleClick){double mx=click.x(),my=click.y();int button=click.button();
        if(button==0){
            int w=Math.min(PW,width-24),x=px,y=py;
            if(mx>=x+w-104&&mx<=x+w-18&&my>=y+58&&my<=y+82){ItemFinderClient.rescan();return true;}
            if(my>=y+81&&my<=y+105){List<String> hints=ItemFinderClient.suggestions();int suggestionWidth=Math.max(48,(w-140)/2);
                for(int i=0;i<hints.size();i++){int sx=x+112+i*(suggestionWidth+8);if(mx>=sx&&mx<=sx+suggestionWidth){
                    ItemFinderClient.chooseSuggestion(hints.get(i));if(searchBox!=null){searchBox.setValue(hints.get(i));searchBox.setFocused(true);setFocused(searchBox);}return true;}}}
            if(my>=y+112&&my<=y+134){
                if(mx>=x+18&&mx<=x+100)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.ALL);
                if(mx>=x+108&&mx<=x+190)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.BLOCKS);
                if(mx>=x+198&&mx<=x+280)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.ITEMS);
                if(mx>=x+288&&mx<=x+370)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.ENTITIES);
                return true;
            }
            if(my>=y+139&&my<=y+163){
                if(mx>=x+18&&mx<=x+98)ItemFinderClient.selectAll();
                else if(mx>=x+104&&mx<=x+182)ItemFinderClient.clearSelection();
                else if(mx>=x+188&&mx<=x+280){
                    ItemFinderClient.clearSearch();if(searchBox!=null)searchBox.setValue("");
                }else if(mx>=x+286&&mx<=x+392)ItemFinderClient.toggleHighlights();
                else if(mx>=x+398&&mx<=x+482)ItemFinderClient.cycleOutlineColor();
                return true;
            }
            if(my>=y+170&&my<=y+194){
                String preset=null;
                if(mx>=x+112&&mx<=x+178)preset="diamond,emerald,iron,gold,ancient_debris";
                else if(mx>=x+183&&mx<=x+259)preset="chest,barrel,shulker";
                else if(mx>=x+264&&mx<=x+346)preset="redstone,hopper,dispenser,observer";
                else if(mx>=x+351&&mx<=x+413)preset="zombie,skeleton,creeper,spider";
                else if(mx>=x+418&&mx<=x+482)preset="cow,pig,sheep,chicken,horse";
                if(preset!=null&&searchBox!=null)searchBox.setValue(preset);
                return true;
            }
            int top=y+223;
            if(mx>=x+18&&mx<=x+w-18&&my>=top&&my<y+Math.min(PH,height-24)-34){
                int index=scroll+(int)((my-top)/RH);List<ItemFinderClient.SearchResult> rs=ItemFinderClient.results();
                if(index>=0&&index<rs.size())ItemFinderClient.toggleSelection(rs.get(index));
                return true;
            }
        }
        return super.mouseClicked(click,doubleClick);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        int max=Math.max(0,ItemFinderClient.results().size()-6);
        scroll=Math.max(0,Math.min(max,scroll-(int)Math.signum(v)*3));return true;
    }
}