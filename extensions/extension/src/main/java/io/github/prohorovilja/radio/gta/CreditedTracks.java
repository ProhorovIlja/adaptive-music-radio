package io.github.prohorovilja.radio.gta;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Fetches only public credit metadata, on explicit request. No audio or user identifiers. */
final class CreditedTracks {
    private static final int MAX_BYTES=2*1024*1024;
    private static JSONObject cached;
    private CreditedTracks(){}
    private static final Map<String,String> STATION_IDS;
    static {
        Map<String,String> m=new LinkedHashMap<>();
        m.put("flash","flash-fm");m.put("stockyard","stockyard-fm");m.put("circoloco","circoloco-records");
        m.put("vice","vice-city-fm");m.put("vrock","v-rock");m.put("chamber","the-chamber");
        m.put("emotion","emotion-98-3");m.put("honey","honey-fm");m.put("dirtysouth","dirty-south-classics");
        m.put("vcrr","vice-city-rap-radio");m.put("cocoteo","cocoteo-fm");m.put("ola","radio-la-ola");
        m.put("afrobank","afro-bank-fm");m.put("worldwide","worldwide-fm");m.put("kaleidoscope","kaleidoscope-fm");
        m.put("onu","radio-on-u");m.put("country","back-country");m.put("blues","gloriana-blues-radio");
        m.put("jazz","leonida-jazz-radio");m.put("symphony","symphony-fm");m.put("vault","the-vault-radio");
        m.put("sniper","the-sniper-of-la-perle");
        STATION_IDS=Collections.unmodifiableMap(m);
    }
    static final class Song {
        final String artist,title,station,guestSet;
        Song(String artist,String title,String station,String guestSet){
            this.artist=artist;this.title=title;this.station=station;this.guestSet=guestSet;
        }
        String label(){return artist+" — "+title;}
        String fullLabel(){return label()+"  |  "+station+(guestSet.isEmpty()?"":" / "+guestSet);}
    }
    static synchronized List<Song> forStation(StationCatalog.Station station) throws Exception {
        String id=STATION_IDS.get(station.id);
        if(id==null)return Collections.emptyList();
        if(cached==null)cached=fetch();
        JSONArray stations=cached.getJSONArray("stations");
        for(int i=0;i<stations.length();i++){
            JSONObject row=stations.getJSONObject(i);
            if(id.equals(row.optString("id")))return parseStation(row);
        }
        return Collections.emptyList();
    }
    static synchronized List<Song> allSongs(boolean refresh)throws Exception{
        if(refresh||cached==null)cached=fetch();
        JSONArray stations=cached.getJSONArray("stations");
        List<Song> result=new ArrayList<>();
        for(int i=0;i<stations.length();i++){
            JSONObject row=stations.getJSONObject(i);
            if(STATION_IDS.containsValue(row.optString("id")))result.addAll(parseStation(row));
        }
        return Collections.unmodifiableList(result);
    }
    private static List<Song> parseStation(JSONObject row){
        String station=row.optString("name","");
        List<Song> result=new ArrayList<>();
        collect(row.optJSONArray("songs"),result,station,"");
        JSONArray sets=row.optJSONArray("guestSets");
        if(sets!=null)for(int j=0;j<sets.length();j++){
            JSONObject guest=sets.optJSONObject(j);
            if(guest!=null)collect(guest.optJSONArray("songs"),result,station,guest.optString("name",guest.optString("host","Guest set")));
        }
        return Collections.unmodifiableList(result);
    }
    private static void collect(JSONArray songs,List<Song> out,String station,String guest){
        if(songs==null)return;
        for(int i=0;i<songs.length()&&out.size()<500;i++){
            JSONObject item=songs.optJSONObject(i);
            if(item==null)continue;
            String artist=item.optString("artist","").trim();
            String title=item.optString("title","").trim();
            if(!artist.isEmpty()&&!title.isEmpty()&&artist.length()<=300&&title.length()<=300)
                out.add(new Song(artist,title,station,guest));
        }
    }
    private static JSONObject fetch()throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(StationSources.CREDIT_DATA).openConnection();
        long deadline=System.nanoTime()+10_000_000_000L;
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(3500);c.setReadTimeout(3500);
            c.setRequestProperty("Accept","application/json");
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(c.getResponseCode()!=200)throw new IOException("Tracklist unavailable");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];
                for(int n;(n=in.read(buffer))!=-1;){
                    if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline||
                        out.size()+n>MAX_BYTES)throw new IOException("Tracklist request limit");
                    out.write(buffer,0,n);
                }
                JSONObject json=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
                if(!"https://www.rockstargames.com/VI/credits".equals(json.optString("source"))||
                    json.getJSONArray("stations").length()>100)
                    throw new IOException("Unexpected source metadata");
                return json;
            }
        }finally{c.disconnect();}
    }
}
