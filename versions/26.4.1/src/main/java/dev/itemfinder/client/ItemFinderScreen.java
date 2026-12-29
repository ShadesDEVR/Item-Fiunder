package dev.itemfinder.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class ItemFinderScreen extends Screen {
    private static final int PW=500, PH=356, RH=27;
    private EditBox searchBox;
    private int px,py,scroll;
    public ItemFinderScreen(){super(Component.literal("Item Finder"));}
    @Override protected void init(){
        px=Math.max(12,(width-Math.min(PW,width-24))/2);py=Math.max(12,(height-Math.min(PH,height-24))/2);
        int w=Math.min(PW,width-24);
        searchBox=new EditBox(font,px+18,py+59,w-132,22,Component.literal("Search"));
        searchBox.setMaxLength(80);searchBox.setHint(Component.literal("Search blocks or dropped items..."));
        searchBox.setValue(ItemFinderClient.query());searchBox.setResponder(ItemFinderClient::setQuery);
        addRenderableWidget(searchBox);setFocused(searchBox);searchBox.setFocused(true);
    }
    private void text(GuiGraphics g,String s,int x,int y,int color){g.text(font,s,x,y,color);}
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        renderTransparentBackground(g);
        int w=Math.min(PW,width-24),h=Math.min(PH,height-24),x=px,y=py;
        g.fill(0,0,width,height,0x99040A13);g.fill(x,y,x+w,y+h,0xF0121D2C);
        g.fill(x,y,x+w,y+4,0xFF20D6C7);g.fill(x,y+4,x+w,y+5,0xFF2D4258);
        text(g,"ITEM FINDER",x+18,y+15,0xFFFFFFFF);
        text(g,"Search the loaded world",x+18,y+31,0xFF8EA8C2);
        text(g,"DEFAULT KEY:  =   ·   Rebind in Options > Controls",x+18,y+45,0xFF6E849C);
        int rx=x+w-104;g.fill(rx,y+58,rx+86,y+82,0xFF244054);text(g,"RESCAN",rx+21,y+66,0xFFBDFBF3);
        String[] tabs={"ALL","BLOCKS","DROPS"};
        for(int i=0;i<3;i++){int tx=x+18+i*91;boolean active=ItemFinderClient.filter().label().equals(tabs[i]);
            g.fill(tx,y+91,tx+82,y+113,active?0xFF176B6A:0xFF1B2B3C);text(g,tabs[i],tx+22,y+98,active?0xFFFFFFFF:0xFF91A8BD);}
        g.fill(x+18,y+120,x+w-18,y+121,0xFF304357);
        text(g,"MATCHES",x+20,y+126,0xFF7F9AB4);text(g,"COORDINATES",x+w-160,y+126,0xFF7F9AB4);
        List<ItemFinderClient.SearchResult> rs=ItemFinderClient.results();int top=y+145,visible=Math.min(7,Math.max(0,(h-178)/RH));
        if(rs.isEmpty()){
            String status=ItemFinderClient.query().isBlank()?"Type an item or block name to begin searching.":"Scanning loaded chunks... "+ItemFinderClient.scannedChunks()+" chunks checked";
            text(g,status,x+26,top+34,0xFF9AB0C6);
            text(g,"Only chunks already loaded by Minecraft are searched.",x+26,top+50,0xFF637D96);
        }else for(int i=0;i<visible&&i+scroll<rs.size();i++){
            var r=rs.get(i+scroll);int ry=top+i*RH;boolean hover=mx>=x+18&&mx<=x+w-18&&my>=ry&&my<ry+RH;
            g.fill(x+18,ry,x+w-18,ry+RH-2,hover?0xFF263D50:(i%2==0?0xFF192A3A:0xFF152434));
            g.fill(x+22,ry+7,x+28,ry+13,r.type().equals("BLOCK")?0xFF20D6C7:0xFF79E36F);
            text(g,r.name(),x+36,ry+5,0xFFF1F6FC);text(g,r.type(),x+36,ry+16,0xFF7894AE);
            BlockPos p=r.pos();text(g,p.getX()+"  "+p.getY()+"  "+p.getZ(),x+w-160,ry+9,0xFFBDFBF3);
        }
        int fy=y+h-26;g.fill(x+18,fy-7,x+w-18,fy-6,0xFF304357);
        text(g,ItemFinderClient.resultCount()+" results · "+ItemFinderClient.scannedChunks()+" chunks scanned",x+18,fy,0xFF7894AE);
        text(g,"ESC to close · key in Controls",x+w-200,fy,0xFF7894AE);
        super.render(g,mx,my,dt);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0){int w=Math.min(PW,width-24),x=px,y=py;
            if(mx>=x+w-104&&mx<=x+w-18&&my>=y+58&&my<=y+82){ItemFinderClient.rescan();return true;}
            if(my>=y+91&&my<=y+113){
                if(mx>=x+18&&mx<=x+100)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.ALL);
                if(mx>=x+109&&mx<=x+191)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.BLOCKS);
                if(mx>=x+200&&mx<=x+282)ItemFinderClient.setFilter(ItemFinderClient.SearchFilter.ITEMS);
                return true;
            }
        }return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        int max=Math.max(0,ItemFinderClient.results().size()-7);
        scroll=Math.max(0,Math.min(max,scroll-(int)Math.signum(v)*3));return true;
    }
}