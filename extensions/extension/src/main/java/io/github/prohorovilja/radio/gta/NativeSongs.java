package io.github.prohorovilja.radio.gta;

import android.net.Uri;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.text.Normalizer;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
import radio.adaptive.CreditMatch;

/**
 * Optional bridge to Morphe's existing public WebRequests extension.
 * It never reads account tokens or modifies likes/playlists. All requests are user initiated.
 * A missing or changed extension fails closed; ordinary native search remains available.
 */
final class NativeSongs {
    private static final String WEB="app.morphe.extension.music.shared.WebRequests";
    private static final String SEARCH="app.morphe.extension.music.patches.EnableAudioVideoSwitchPatch";
    private NativeSongs(){}
    static final class Match {
        final String id,title,artist,kind;
        final int seconds;
        Match(String id,String title,String artist,String kind,int seconds){
            this.id=id;this.title=title;this.artist=artist;this.kind=kind;this.seconds=seconds;
        }
        String label(){return artist+" — "+title+(seconds>0?" ("+(seconds/60)+":"+String.format(Locale.ROOT,"%02d",seconds%60)+")":"")+
            ("MUSIC_VIDEO_TYPE_ATV".equals(kind)?" • Song":"MUSIC_VIDEO_TYPE_OMV".equals(kind)?" • Music video":"");}
    }
    static final class RadioPage {
        final Match seed;
        final List<Match> candidates;
        RadioPage(Match seed,List<Match> candidates){this.seed=seed;this.candidates=Collections.unmodifiableList(new ArrayList<>(candidates));}
    }
    static boolean available(){
        try{
            Class.forName(WEB).getMethod("requestWebRemix",String.class,JSONObject.class);
            Class.forName(WEB).getField("SONGS_FILTER");
            Class.forName(SEARCH).getField("SEARCH_URL");
            return true;
        }catch(ReflectiveOperationException|LinkageError ex){return false;}
    }
    static String normalize(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replaceAll("[\\p{P}\\p{Z}\\s]+"," ").trim();
    }
    // Preserve qualifiers (live, remix, remaster, clean, etc.). Do not strip featured artists.
    static boolean same(String expected,String actual){
        String a=normalize(expected),b=normalize(actual);return !a.isEmpty()&&a.equals(b);
    }
    static List<Match> find(String artist,String title)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        Class<?> web=Class.forName(WEB);
        String url=(String)Class.forName(SEARCH).getField("SEARCH_URL").get(null);
        Uri endpoint=Uri.parse(url);
        if(!"https".equals(endpoint.getScheme())||!"music.youtube.com".equals(endpoint.getHost())
            ||!"/youtubei/v1/search".equals(endpoint.getPath()))throw new IOException("Unexpected search endpoint");
        String filter=(String)web.getField("SONGS_FILTER").get(null);
        JSONObject request=new JSONObject().put("query",artist+" "+title).put("params",filter);
        Method method=web.getMethod("requestWebRemix",String.class,JSONObject.class);
        JSONObject response=(JSONObject)method.invoke(null,url,request);
        List<JSONObject> rows=new ArrayList<>();
        collect(response,rows,0);
        Map<String,Match> unique=new LinkedHashMap<>();
        for(JSONObject row:rows){
            JSONArray columns=row.optJSONArray("flexColumns");
            if(columns==null||columns.length()<2)continue;
            String candidateTitle=columnText(columns.optJSONObject(0));
            String candidateArtist=artistText(columns.optJSONObject(1));
            if(!CreditMatch.title(title,candidateTitle)||!CreditMatch.artist(artist,candidateArtist))continue;
            JSONObject item=row.optJSONObject("playlistItemData");
            String id=item==null?"":item.optString("videoId");
            if(!StationCatalog.validVideo(id)){
                JSONObject endpointObject=row.optJSONObject("navigationEndpoint");
                JSONObject watch=endpointObject==null?null:endpointObject.optJSONObject("watchEndpoint");
                id=watch==null?"":watch.optString("videoId");
            }
            if(row.has("unplayableText")||!row.optBoolean("isPlayable",true))continue;
            String type=musicType(row.optJSONObject("navigationEndpoint"));
            if(type.isEmpty()){
                JSONObject overlay=row.optJSONObject("overlay");
                JSONObject thumbnail=overlay==null?null:overlay.optJSONObject("musicItemThumbnailOverlayRenderer");
                JSONObject content=thumbnail==null?null:thumbnail.optJSONObject("content");
                JSONObject button=content==null?null:content.optJSONObject("musicPlayButtonRenderer");
                type=musicType(button==null?null:button.optJSONObject("playNavigationEndpoint"));
            }
            if(!type.isEmpty()&&!"MUSIC_VIDEO_TYPE_ATV".equals(type)&&!"MUSIC_VIDEO_TYPE_OMV".equals(type))continue;
            if(StationCatalog.validVideo(id))unique.put(id,new Match(id,candidateTitle,candidateArtist,type,duration(columns.optJSONObject(1))));
        }
        return new ArrayList<>(unique.values());
    }
    private static JSONArray runs(JSONObject column){
        JSONObject renderer=column==null?null:column.optJSONObject("musicResponsiveListItemFlexColumnRenderer");
        JSONObject text=renderer==null?null:renderer.optJSONObject("text");
        return text==null?null:text.optJSONArray("runs");
    }
    private static String columnText(JSONObject column){
        JSONArray runs=runs(column);StringBuilder out=new StringBuilder();
        if(runs!=null)for(int i=0;i<runs.length();i++){
            JSONObject run=runs.optJSONObject(i);if(run!=null)out.append(run.optString("text"));
        }
        return out.toString();
    }
    private static String artistText(JSONObject column){
        JSONArray runs=runs(column);List<String> artists=new ArrayList<>();
        if(runs!=null)for(int i=0;i<runs.length();i++){
            JSONObject run=runs.optJSONObject(i);if(run==null)continue;
            JSONObject n=run.optJSONObject("navigationEndpoint");
            JSONObject b=n==null?null:n.optJSONObject("browseEndpoint");
            JSONObject context=b==null?null:b.optJSONObject("browseEndpointContextSupportedConfigs");
            JSONObject config=context==null?null:context.optJSONObject("browseEndpointContextMusicConfig");
            String page=config==null?"":config.optString("pageType");
            if("MUSIC_PAGE_TYPE_ARTIST".equals(page)||"MUSIC_PAGE_TYPE_USER_CHANNEL".equals(page)){
                String name=run.optString("text").trim();if(!name.isEmpty())artists.add(name);
            }
        }
        return String.join(", ",artists);
    }
    private static void collect(Object node,List<JSONObject> out,int depth){
        if(depth>32||out.size()>=60)return;
        if(node instanceof JSONObject){
            JSONObject obj=(JSONObject)node;
            JSONObject row=obj.optJSONObject("musicResponsiveListItemRenderer");
            if(row!=null){out.add(row);return;}
            for(Iterator<String> it=obj.keys();it.hasNext()&&out.size()<60;)collect(obj.opt(it.next()),out,depth+1);
        }else if(node instanceof JSONArray){
            JSONArray arr=(JSONArray)node;
            for(int i=0;i<arr.length()&&out.size()<60;i++)collect(arr.opt(i),out,depth+1);
        }
    }
    private static String musicType(JSONObject nav){
        JSONObject watch=nav==null?null:nav.optJSONObject("watchEndpoint");
        JSONObject config=watch==null?null:watch.optJSONObject("watchEndpointMusicSupportedConfigs");
        JSONObject music=config==null?null:config.optJSONObject("watchEndpointMusicConfig");
        return music==null?"":music.optString("musicVideoType");
    }
    private static int seconds(String value){
        if(value==null||!value.matches("[0-9]{1,3}:[0-5][0-9](?::[0-5][0-9])?"))return 0;
        int n=0;for(String part:value.split(":"))n=n*60+Integer.parseInt(part);
        return n<=21600?n:0;
    }
    private static int duration(JSONObject column){
        JSONArray a=runs(column);
        if(a!=null)for(int i=a.length()-1;i>=0;i--){
            JSONObject run=a.optJSONObject(i);
            int seconds=run==null?0:seconds(run.optString("text"));
            if(seconds>0)return seconds;
        }
        return 0;
    }
    /** Read one page of the native audio-radio response; no authenticated session or continuation. */
    static List<Match> radio(String videoId)throws Exception{return radioPage(videoId).candidates;}
    static RadioPage radioPage(String videoId)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        if(!StationCatalog.validVideo(videoId))throw new IOException("Invalid seed");
        Class<?> web=Class.forName(WEB);
        String url=(String)Class.forName(SEARCH).getField("SEARCH_URL").get(null);
        Uri endpoint=Uri.parse(url);
        if(!"https".equals(endpoint.getScheme())||!"music.youtube.com".equals(endpoint.getHost())||
            !"/youtubei/v1/search".equals(endpoint.getPath()))throw new IOException("Unexpected endpoint");
        Uri next=endpoint.buildUpon().path("/youtubei/v1/next").build();
        JSONObject body=new JSONObject().put("videoId",videoId)
            .put("playlistId","RDAMVM"+videoId).put("isAudioOnly",true)
            .put("enablePersistentPlaylistPanel",true).put("tunerSettingValue","AUTOMIX_SETTING_NORMAL")
            .put("params","wAEB");
        JSONObject response=(JSONObject)web.getMethod("requestWebRemix",String.class,JSONObject.class)
            .invoke(null,next.toString(),body);
        List<JSONObject> panels=new ArrayList<>();
        collectPanels(response,panels,0);
        Map<String,Match> result=new LinkedHashMap<>();
        Match seed=null;
        for(JSONObject panel:panels){
            JSONArray entries=panel.optJSONArray("contents");
            if(entries==null)continue;
            for(int i=0;i<entries.length()&&result.size()<100;i++){
                JSONObject entry=entries.optJSONObject(i);if(entry==null)continue;
                JSONObject row=entry.optJSONObject("playlistPanelVideoRenderer");
                if(row==null){
                    JSONObject wrapper=entry.optJSONObject("playlistPanelVideoWrapperRenderer");
                    JSONObject primary=wrapper==null?null:wrapper.optJSONObject("primaryRenderer");
                    row=primary==null?null:primary.optJSONObject("playlistPanelVideoRenderer");
                }
                if(row==null||row.has("unplayableText")||!row.optBoolean("isPlayable",true))continue;
                String id=row.optString("videoId");
                if(!StationCatalog.validVideo(id))continue;
                String type=musicType(row.optJSONObject("navigationEndpoint"));
                if(!"MUSIC_VIDEO_TYPE_ATV".equals(type)&&!"MUSIC_VIDEO_TYPE_OMV".equals(type))continue;
                String title=text(row.optJSONObject("title"));
                String artist=artists(row.optJSONObject("longBylineText"));
                if(artist.isEmpty())artist=artists(row.optJSONObject("shortBylineText"));
                if(!title.isEmpty()&&!artist.isEmpty()){
                    Match match=new Match(id,title,artist,type,seconds(text(row.optJSONObject("lengthText"))));
                    if(id.equals(videoId))seed=match;else result.putIfAbsent(id,match);
                }
            }
            if(seed!=null&&!result.isEmpty())break;
        }
        return new RadioPage(seed,new ArrayList<>(result.values()));
    }
    private static String text(JSONObject value){
        if(value==null)return "";
        JSONArray runs=value.optJSONArray("runs");
        if(runs==null)return value.optString("simpleText","");
        StringBuilder out=new StringBuilder();
        for(int i=0;i<runs.length();i++){
            JSONObject row=runs.optJSONObject(i);if(row!=null)out.append(row.optString("text"));
        }
        return out.toString().trim();
    }
    private static String artists(JSONObject value){
        if(value==null)return "";
        JSONArray runs=value.optJSONArray("runs");
        if(runs==null)return "";
        List<String> names=new ArrayList<>();
        for(int i=0;i<runs.length();i++){
            JSONObject row=runs.optJSONObject(i);if(row==null)continue;
            JSONObject nav=row.optJSONObject("navigationEndpoint");
            JSONObject browse=nav==null?null:nav.optJSONObject("browseEndpoint");
            JSONObject ctx=browse==null?null:browse.optJSONObject("browseEndpointContextSupportedConfigs");
            JSONObject cfg=ctx==null?null:ctx.optJSONObject("browseEndpointContextMusicConfig");
            String type=cfg==null?"":cfg.optString("pageType");
            if("MUSIC_PAGE_TYPE_ARTIST".equals(type)||"MUSIC_PAGE_TYPE_USER_CHANNEL".equals(type)){
                String name=row.optString("text").trim();if(!name.isEmpty())names.add(name);
            }
        }
        return String.join(", ",names);
    }
    private static void collectPanels(Object node,List<JSONObject> out,int depth){
        if(depth>32||out.size()>=4)return;
        if(node instanceof JSONObject){
            JSONObject obj=(JSONObject)node;
            JSONObject panel=obj.optJSONObject("playlistPanelRenderer");
            if(panel!=null){out.add(panel);return;}
            for(Iterator<String> it=obj.keys();it.hasNext()&&out.size()<4;)collectPanels(obj.opt(it.next()),out,depth+1);
        }else if(node instanceof JSONArray){
            JSONArray arr=(JSONArray)node;
            for(int i=0;i<arr.length()&&out.size()<4;i++)collectPanels(arr.opt(i),out,depth+1);
        }
    }
    static String queueUrl(List<String> ids)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        if(ids.isEmpty()||ids.size()>25||new HashSet<>(ids).size()!=ids.size())throw new IOException("Invalid queue size or duplicate ID");
        for(String id:ids)if(!StationCatalog.validVideo(id))throw new IOException("Invalid song ID");
        if(ids.size()==1)return "https://music.youtube.com/watch?v="+ids.get(0);
        // Same public temporary-playlist route used by Morphe music links. No account write.
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://www.youtube.com/watch_videos?video_ids="+
            String.join(",",ids)).openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(5000);
            int status=c.getResponseCode();
            if(status<300||status>=400)throw new IOException("No playlist redirect");
            String location=c.getHeaderField("Location");
            if(location==null)throw new IOException("Missing playlist redirect");
            Uri redirect=Uri.parse(new URL(new URL("https://www.youtube.com"),location).toString());
            String host=redirect.getHost();
            if(!"https".equals(redirect.getScheme())||redirect.getUserInfo()!=null||
                (redirect.getPort()!=-1&&redirect.getPort()!=443)||!("www.youtube.com".equals(host)
                ||"youtube.com".equals(host)||"music.youtube.com".equals(host)))throw new IOException("Unexpected redirect");
            String list=redirect.getQueryParameter("list");
            if(list==null||!list.matches("(?:TL|PL|OLAK5uy_)[A-Za-z0-9_-]{8,180}"))
                throw new IOException("No recognized temporary playlist");
            return Uri.parse("https://music.youtube.com/watch").buildUpon()
                .appendQueryParameter("v",ids.get(0)).appendQueryParameter("list",list).build().toString();
        }finally{c.disconnect();}
    }
}
