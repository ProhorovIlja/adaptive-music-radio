package radio.adaptive;

import java.net.URLEncoder;
import java.util.*;

/** Provider-specific request/response contracts, without hard-coded credentials.
 * Invoke off the UI thread, only in response to an explicit radio request.
 */
public final class ProviderCatalog {
    private ProviderCatalog() {}
    public interface JsonTransport {
        // Must enforce a deadline, HTTPS, response limits, and must not log URLs or credentials.
        Map<String,Object> get(String url) throws Exception;
    }
    public interface Resolver {
        // Native search + identity and regional availability validation.
        // Return only results whose metadata was actually verified; enforce the request deadline.
        List<AdaptiveRadio.Track> resolve(Hint hint) throws Exception;
    }
    public static final class Hint {
        public final AdaptiveRadio.Source source;
        public final String artist,title,mbid;
        public final int rank;
        public final double score;
        public Hint(AdaptiveRadio.Source source,String artist,String title,String mbid,int rank,double score){
            this.source=Objects.requireNonNull(source);this.artist=artist;this.title=title;this.mbid=mbid;
            this.rank=Math.max(1,rank);this.score=score;
        }
    }
    /** Explicitly opt in by passing an API key. Only the current seed metadata is transmitted. */
    public static List<Hint> lastFm(JsonTransport net, AdaptiveRadio.Track seed,String apiKey,int count)
        throws Exception {
        if(apiKey==null || apiKey.trim().isEmpty() || seed.artist.isEmpty() || seed.title.isEmpty())
            return Collections.emptyList();
        int n=Math.min(100,Math.max(1,count));
        String url="https://ws.audioscrobbler.com/2.0/?method=track.getsimilar&format=json&artist="
            +encode(seed.artist)+"&track="+encode(seed.title)+"&api_key="+encode(apiKey)+"&limit="+n;
        Map<String,Object> data=net.get(url);
        if(data.containsKey("error"))return Collections.emptyList();
        List<Hint> result=new ArrayList<>();
        int rank=0;
        for(Object item:list(map(data.get("similartracks")).get("track"))){
            rank++;
            if(rank>n)break;
            Map<String,Object> m=map(item);
            String artist=str(map(m.get("artist")).get("name"));
            String title=str(m.get("name"));
            if(artist.isEmpty()||title.isEmpty())continue;
            result.add(new Hint(AdaptiveRadio.Source.LAST_FM,artist,title,uuid(str(m.get("mbid"))),
                rank,number(m.get("match"))));
        }
        return Collections.unmodifiableList(result);
    }
    /** ListenBrainz returns precomputed personalized recording MBIDs, not YouTube video IDs. */
    public static List<Hint> listenBrainz(JsonTransport net,String username,int count) throws Exception {
        if(username==null||username.trim().isEmpty())return Collections.emptyList();
        int n=Math.min(100,Math.max(1,count));
        String url="https://api.listenbrainz.org/1/cf/recommendation/user/"
            +encode(username).replace("+","%20")+"/recording?count="+n;
        Map<String,Object> data=net.get(url);
        List<Hint> result=new ArrayList<>();
        int rank=0;
        for(Object item:list(map(data.get("payload")).get("mbids"))){
            if(++rank>n)break;
            String id=uuid(str(map(item).get("recording_mbid")));
            // Raw collaborative-filter score is not a calibrated probability. Use rank only.
            if(!id.isEmpty())result.add(new Hint(AdaptiveRadio.Source.LISTENBRAINZ,"","",id,rank,Double.NaN));
        }
        return Collections.unmodifiableList(result);
    }
    public static final class RecordingMetadata {
        public final String mbid,artist,title;
        public final int seconds;
        private RecordingMetadata(String mbid,String artist,String title,int seconds){
            this.mbid=mbid;this.artist=artist;this.title=title;this.seconds=seconds;
        }
    }
    /** Public recording lookup. The transport must enforce MusicBrainz's one-request-per-second limit. */
    public static RecordingMetadata musicBrainzRecording(JsonTransport net,String mbid)throws Exception{
        String id=uuid(mbid==null?"":mbid);
        if(id.isEmpty())return null;
        Map<String,Object> row=net.get("https://musicbrainz.org/ws/2/recording/"+id+"?inc=artist-credits&fmt=json");
        if(!id.equalsIgnoreCase(str(row.get("id"))))return null;
        String title=str(row.get("title"));
        StringBuilder artist=new StringBuilder();
        for(Object value:list(row.get("artist-credit"))){
            Map<String,Object> credit=map(value);
            String name=str(credit.get("name"));
            if(name.isEmpty())name=str(map(credit.get("artist")).get("name"));
            if(name.isEmpty())return null;
            artist.append(name);
            Object join=credit.get("joinphrase");
            if(join instanceof String)artist.append((String)join);
        }
        Object length=row.get("length");
        long ms=length instanceof Number?((Number)length).longValue():0;
        if(title.isEmpty()||artist.toString().trim().isEmpty()||ms<=0||ms>21_600_000L)return null;
        return new RecordingMetadata(id,artist.toString().trim(),title,(int)((ms+500)/1000));
    }
    /** Reject ambiguous results instead of queueing the wrong song. Provider failures are isolated. */
    public static List<AdaptiveRadio.Candidate> resolve(Collection<Hint> hints,Resolver resolver,
                                                        int maximumLookups,long deadlineNanos) {
        List<AdaptiveRadio.Candidate> result=new ArrayList<>();
        int remaining=Math.min(100,Math.max(0,maximumLookups));
        for(Hint h:hints){
            if(remaining--<=0 || Thread.currentThread().isInterrupted() ||
                System.nanoTime()-deadlineNanos>=0)break;
            try {
                List<AdaptiveRadio.Track> matches=resolver.resolve(h);
                if(matches==null)continue;
                Map<String,AdaptiveRadio.Track> distinct=new TreeMap<>();
                for(AdaptiveRadio.Track t:matches){
                    if(!t.playable())continue;
                    boolean hasId=!h.mbid.isEmpty()&&h.mbid.equalsIgnoreCase(t.recordingId);
                    if(!h.mbid.isEmpty()&&!t.recordingId.isEmpty()&&!hasId)continue;
                    if(!h.artist.isEmpty()&&!h.title.isEmpty()){
                        AdaptiveRadio.Track expected=new AdaptiveRadio.Track("",h.artist,h.title,h.mbid,
                            t.version,0,false,0,null);
                        // Version is not assumed to be verified by this call; it is the resolver's contract.
                        if(!AdaptiveRadio.sameRecording(expected,t))continue;
                        if(!hasId && !t.version.isEmpty() && !t.version.equals("studio") &&
                            !h.title.toLowerCase(Locale.ROOT).contains(t.version))continue;
                    } else if(!hasId)continue;
                    distinct.put(t.videoId,t);
                }
                if(distinct.size()==1)
                    result.add(new AdaptiveRadio.Candidate(distinct.values().iterator().next(),h.source,h.rank,h.score));
            } catch(InterruptedException ex){
                Thread.currentThread().interrupt();break;
            } catch(Exception ex){
                // No sensitive metadata or URLs in logs. Native radio remains available.
            }
        }
        return Collections.unmodifiableList(result);
    }
    private static String encode(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    private static String uuid(String s){return s.matches("(?i)[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")?s.toLowerCase(Locale.ROOT):"";}
    private static String str(Object x){return x instanceof String?((String)x).trim():"";}
    private static double number(Object x){
        try {double d=x instanceof Number?((Number)x).doubleValue():Double.parseDouble(str(x));
            return Double.isFinite(d)&&d>=0&&d<=1?d:Double.NaN;
        }catch(NumberFormatException e){return Double.NaN;}
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> map(Object x){return x instanceof Map?(Map<String,Object>)x:Collections.emptyMap();}
    private static List<?> list(Object x){return x instanceof List?(List<?>)x:Collections.emptyList();}
}
