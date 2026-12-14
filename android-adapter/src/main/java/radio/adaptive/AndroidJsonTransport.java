package radio.adaptive;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Android-only implementation. Keep API keys in local protected settings, never log URLs. */
public final class AndroidJsonTransport implements ProviderCatalog.JsonTransport {
    private static final Set<String> HOSTS=new HashSet<>(Arrays.asList(
        "ws.audioscrobbler.com","api.listenbrainz.org","musicbrainz.org"));
    private static final int MAX_BYTES=1024*1024;
    private static long nextMusicBrainzNanos;
    private final long deadlineNanos;
    public AndroidJsonTransport(long deadlineNanos){this.deadlineNanos=deadlineNanos;}
    private int timeout()throws IOException {
        long left=(deadlineNanos-System.nanoTime())/1000000L;
        if(left<=0 || Thread.currentThread().isInterrupted())throw new InterruptedIOException("Request deadline");
        return (int)Math.min(2500,left);
    }
    @Override public Map<String,Object> get(String address)throws Exception {
        URL url=new URL(address);
        if(!"https".equals(url.getProtocol())||!HOSTS.contains(url.getHost())||
            (url.getPort()!=-1&&url.getPort()!=443)||url.getUserInfo()!=null)
            throw new IOException("Provider URL rejected");
        if("musicbrainz.org".equals(url.getHost()))reserveMusicBrainzSlot();
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(timeout());c.setReadTimeout(timeout());
            c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("User-Agent","AdaptiveMusicRadio/0.2 (https://github.com/ProhorovIlja/adaptive-music-radio)");
            int status=c.getResponseCode();
            if(status==204)return Collections.emptyMap();
            if(status!=200)throw new IOException("Provider HTTP "+status);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buffer=new byte[4096];
                for(int n;(n=in.read(buffer))!=-1;){
                    timeout();
                    if(bytes.size()+n>MAX_BYTES)throw new IOException("Provider response too large");
                    bytes.write(buffer,0,n);
                }
            }
            return object(new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8)),0);
        }finally{c.disconnect();}
    }
    private void reserveMusicBrainzSlot()throws Exception{
        synchronized(AndroidJsonTransport.class){
            timeout();
            long wait=nextMusicBrainzNanos-System.nanoTime();
            if(wait>0){
                if(wait>=deadlineNanos-System.nanoTime())throw new InterruptedIOException("Request deadline");
                java.util.concurrent.TimeUnit.NANOSECONDS.sleep(wait);
            }
            timeout();nextMusicBrainzNanos=System.nanoTime()+1_100_000_000L;
        }
    }
    private static Object value(Object v,int depth)throws JSONException{
        if(depth>32)throw new JSONException("JSON nesting limit");
        if(v instanceof JSONObject)return object((JSONObject)v,depth+1);
        if(v instanceof JSONArray){
            JSONArray a=(JSONArray)v;List<Object> list=new ArrayList<>();
            for(int i=0;i<a.length();i++)list.add(value(a.get(i),depth+1));
            return list;
        }
        return v==JSONObject.NULL?null:v;
    }
    private static Map<String,Object> object(JSONObject json,int depth)throws JSONException{
        if(depth>32)throw new JSONException("JSON nesting limit");
        Map<String,Object> out=new HashMap<>();
        for(Iterator<String> it=json.keys();it.hasNext();){String k=it.next();out.put(k,value(json.get(k),depth+1));}
        return out;
    }
}
