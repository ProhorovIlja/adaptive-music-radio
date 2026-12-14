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
    static final class Song {
        final String artist,title;
        Song(String artist,String title){this.artist=artist;this.title=title;}
        String label(){return artist+" — "+title;}
    }
    static synchronized List<Song> forStation(StationCatalog.Station station) throws Exception {
        if(cached==null)cached=fetch();
        JSONArray stations=cached.getJSONArray("stations");
        String expected=normalize(station.name);
        if(station.id.equals("vcrr"))expected="vicecityrapradio";
        if(station.id.equals("circoloco"))expected="circolocorecords";
        for(int i=0;i<stations.length();i++){
            JSONObject row=stations.getJSONObject(i);
            String name=normalize(row.optString("name"));
            boolean match=name.equals(expected)||(station.id.equals("vcrr")&&
                (name.equals("vcrr")||name.equals("vicecityrapradiovcrr")))||
                (station.id.equals("chamber")&&name.equals("thechamber"));
            if(!match)continue;
            Map<String,Song> result=new LinkedHashMap<>();
            collect(row.optJSONArray("songs"),result);
            JSONArray sets=row.optJSONArray("guestSets");
            if(sets!=null)for(int j=0;j<sets.length();j++){
                JSONObject guest=sets.optJSONObject(j);
                if(guest!=null)collect(guest.optJSONArray("songs"),result);
            }
            return Collections.unmodifiableList(new ArrayList<>(result.values()));
        }
        return Collections.emptyList();
    }
    private static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
    private static void collect(JSONArray songs,Map<String,Song> out)throws JSONException{
        if(songs==null)return;
        for(int i=0;i<songs.length()&&out.size()<500;i++){
            JSONObject item=songs.optJSONObject(i);
            if(item==null)continue;
            String artist=item.optString("artist","").trim();
            String title=item.optString("title","").trim();
            if(!artist.isEmpty()&&!title.isEmpty()&&artist.length()<=300&&title.length()<=300)
                out.putIfAbsent(artist+((char)0)+title,new Song(artist,title));
        }
    }
    private static JSONObject fetch()throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(StationSources.CREDIT_DATA).openConnection();
        long deadline=System.nanoTime()+10_000_000_000L;
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(3500);c.setReadTimeout(3500);
            c.setRequestProperty("Accept","application/json");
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
