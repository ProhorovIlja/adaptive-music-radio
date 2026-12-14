package radio.adaptive;

import java.text.Normalizer;
import java.util.*;

/** Portable, deterministic recommendation engine. No network, Android or third-party dependency. */
public final class AdaptiveRadio {
    private AdaptiveRadio() {}
    public enum Source { NATIVE, LAST_FM, LISTENBRAINZ, AUDIO, SPOTIFY, APPLE, DEEZER, TIDAL, STATION }
    public enum Feedback { LIKE, DISLIKE, COMPLETED, EARLY_SKIP, REPLAY }
    public enum Mode { BALANCED, FAMILIAR, DISCOVERY, STATION_FAITHFUL, STATION_ADAPTIVE }

    /** Per-request context; no timers, polling or writes to the native library. */
    public static final class Context {
        public final Mode mode;
        private final List<Track> recent;
        private final List<Track> station;
        public Context(Mode mode,Collection<Track> recent,Collection<Track> station) {
            this.mode=Objects.requireNonNull(mode);
            this.recent=bounded(recent,100);
            this.station=bounded(station,1000);
        }
        private static List<Track> bounded(Collection<Track> tracks,int max) {
            Objects.requireNonNull(tracks);
            List<Track> copy=new ArrayList<>();
            for(Track t:tracks) {
                if(copy.size()==max)break;
                if(t!=null)copy.add(t);
            }
            return Collections.unmodifiableList(copy);
        }
        private boolean stationMember(Track t) {
            for(Track credit:station) {
                boolean sameId=credit.videoId.equals(t.videoId);
                boolean sameMbid=!credit.recordingId.isEmpty()&&!t.recordingId.isEmpty()&&
                    norm(credit.recordingId).equals(norm(t.recordingId));
                if(credit.playable()&&(sameId||sameMbid)&&sameRecording(credit,t))return true;
            }
            return false;
        }
    }
    public static final class Track {
        public final String videoId, artist, title, recordingId, version;
        public final int durationSeconds;
        public final boolean available;
        public final double confidence;
        public final double[] embedding;
        public Track(String videoId, String artist, String title, String recordingId,
                     String version, int durationSeconds, boolean available,
                     double confidence, double[] embedding) {
            this.videoId = safe(videoId); this.artist = safe(artist); this.title = safe(title);
            this.recordingId = safe(recordingId); this.version = norm(version);
            this.durationSeconds = Math.max(0, durationSeconds); this.available = available;
            this.confidence = unit(confidence);
            this.embedding = embedding == null ? null : embedding.clone();
        }
        public String key() {
            if (!recordingId.isEmpty()) return "rec:" + norm(recordingId) + ":" + version;
            return "text:" + norm(artist) + "|" + norm(title) + "|" + version;
        }
        public boolean playable() {
            return available && videoId.matches("[A-Za-z0-9_-]{11}") &&
                !norm(artist).isEmpty() && !norm(title).isEmpty() && confidence >= .90;
        }
    }
    public static final class Candidate {
        public final Track track;
        public final Source source;
        public final int rank;
        public final double similarity;
        public Candidate(Track track, Source source, int rank, double similarity) {
            this.track = Objects.requireNonNull(track);
            this.source = Objects.requireNonNull(source);
            this.rank = Math.max(1, rank);
            this.similarity = Double.isFinite(similarity) ? unit(similarity) : Double.NaN;
        }
    }
    public static final class Profile {
        private final LinkedHashMap<String, double[]> tracks = new LinkedHashMap<>(16,.75f,true);
        private final LinkedHashMap<String, double[]> artists = new LinkedHashMap<>(16,.75f,true);
        private final LinkedHashSet<String> blocked = new LinkedHashSet<>();
        public synchronized void observe(Track t, Feedback f) {
            Objects.requireNonNull(t); Objects.requireNonNull(f);
            if (f == Feedback.DISLIKE) { blocked.add(t.key()); blocked.add("vid:"+t.videoId); blocked.add("text:"+textKey(t)); }
            if (f == Feedback.LIKE) { blocked.remove(t.key()); blocked.remove("vid:"+t.videoId); blocked.remove("text:"+textKey(t)); }
            double reward;
            switch(f) {
                case LIKE: reward=1; break;
                case DISLIKE: reward=0; break;
                case COMPLETED: reward=.8; break;
                case REPLAY: reward=.95; break;
                default: reward=.15;
            }
            update(tracks,t.key(),reward,1);
            update(artists,norm(t.artist),reward,.35);
        }
        private void update(LinkedHashMap<String,double[]> map,String key,double reward,double weight) {
            double[] v=map.get(key);
            if(v==null) {v=new double[]{2,2};map.put(key,v);}
            v[0]=1+(v[0]-1)*.985+reward*weight;
            v[1]=1+(v[1]-1)*.985+(1-reward)*weight;
            if(map.size()>4096) map.remove(map.keySet().iterator().next());
        }
        private double mean(Map<String,double[]> map,String key) {
            double[] v=map.get(key); return v==null?.5:v[0]/(v[0]+v[1]);
        }
        synchronized double affinity(Track t) {
            return .65*mean(tracks,t.key())+.35*mean(artists,norm(t.artist));
        }
        synchronized boolean known(Track t) { return tracks.containsKey(t.key()); }
        synchronized boolean blocked(Track t) { return blocked.contains(t.key()) || blocked.contains("vid:"+t.videoId) || blocked.contains("text:"+textKey(t)); }
        public synchronized void clear() { tracks.clear();artists.clear();blocked.clear(); }
    }
    private static final class Evidence {
        Track track;
        final EnumMap<Source,Candidate> sources = new EnumMap<>(Source.class);
        Evidence(Track track) { this.track=track; }
        void add(Candidate c) {
            Candidate old=sources.get(c.source);
            if(old==null || c.rank<old.rank) sources.put(c.source,c);
            if(c.track.confidence>track.confidence ||
                (c.track.confidence==track.confidence &&
                    ((!c.track.recordingId.isEmpty()&&track.recordingId.isEmpty()) ||
                    (c.track.recordingId.isEmpty()==track.recordingId.isEmpty()&&
                        c.track.videoId.compareTo(track.videoId)<0)))) track=c.track;
        }
        double relevance() {
            double sum=0, total=0;
            for(Candidate c:sources.values()) {
                double w=weight(c.source);
                double signal=Double.isNaN(c.similarity) ? 20.0/(19.0+c.rank) :
                    .65*c.similarity+.35*20.0/(19.0+c.rank);
                sum+=w*signal;total+=w;
            }
            double agreement=1-Math.exp(-.6*total);
            return .80*sum/total+.20*agreement;
        }
    }
    private static double weight(Source s) {
        switch(s) {
            case NATIVE: return 1.0;
            case LAST_FM: return .9;
            case LISTENBRAINZ: return .75;
            case STATION: return .8;
            case AUDIO: return 1.0;
            default: return .65;
        }
    }
    /** Only explicit radio sessions qualify. Never mutate a normal playlist or an unknown session. */
    public static boolean radio(String playlistId) {
        return playlistId!=null && playlistId.startsWith("RD") && playlistId.length()>2;
    }
    /** Resolve externally supplied metadata to native results, rejecting different recording versions. */
    public static boolean sameRecording(Track expected, Track actual) {
        if(!norm(expected.artist).equals(norm(actual.artist)) ||
            !norm(expected.title).equals(norm(actual.title)) ||
            !expected.version.equals(actual.version)) return false;
        if(!expected.recordingId.isEmpty() && !actual.recordingId.isEmpty() &&
            !norm(expected.recordingId).equals(norm(actual.recordingId))) return false;
        if(expected.durationSeconds>0 && actual.durationSeconds>0 &&
            Math.abs(expected.durationSeconds-actual.durationSeconds)>Math.max(5,expected.durationSeconds*.035)) return false;
        return actual.playable();
    }
    /** Rank only verified playable tracks; preserve exclusions and prefer a musically coherent sequence. */
    public static List<Track> rank(Track seed, Collection<Candidate> input, Profile profile,
                                  Collection<Track> protectedTracks, int requested, double discovery) {
        return rank(seed,input,profile,protectedTracks,requested,discovery,
            new Context(Mode.BALANCED,Collections.emptyList(),Collections.emptyList()));
    }
    public static List<Track> rank(Track seed,Collection<Candidate> input,Profile profile,
                                   Collection<Track> protectedTracks,int requested,double discovery,
                                   Context context) {
        Objects.requireNonNull(seed);Objects.requireNonNull(input);Objects.requireNonNull(profile);
        Objects.requireNonNull(context);Objects.requireNonNull(protectedTracks);
        final int limit=Math.min(50,Math.max(0,requested));
        final double explore=context.mode==Mode.FAMILIAR?Math.min(.2,unit(discovery)):
            context.mode==Mode.DISCOVERY?Math.max(.75,unit(discovery)):unit(discovery);
        Set<String> usedKeys=new HashSet<>(), usedIds=new HashSet<>();
        Set<String> usedText=new HashSet<>();
        remember(seed,usedKeys,usedIds,usedText);
        for(Track t:protectedTracks) remember(t,usedKeys,usedIds,usedText);
        Map<String,Evidence> grouped=new TreeMap<>();
        Map<String,Evidence> byVideo=new HashMap<>();
        Map<String,Evidence> byText=new HashMap<>();
        Map<String,Integer> recentArtists=new HashMap<>();
        // Context recent list is newest first. Protect exact recordings for the whole window;
        // use the most recent 12 tracks to reduce repeated artists without starving single-artist radio.
        int recentIndex=0;
        for(Track t:context.recent){
            remember(t,usedKeys,usedIds,usedText);
            if(recentIndex++<12){String a=norm(t.artist);recentArtists.put(a,recentArtists.getOrDefault(a,0)+1);}
        }
        int count=0;
        for(Candidate c:input) {
            if(++count>2000) break;
            Track t=c.track;
            if(!t.playable() || profile.blocked(t) || usedKeys.contains(t.key()) ||
               usedIds.contains(t.videoId) || usedText.contains(textKey(t))) continue;
            if(context.mode==Mode.STATION_FAITHFUL&&!context.stationMember(t))continue;
            Evidence e=byVideo.get(t.videoId);
            if(e!=null&&!sameRecording(e.track,t))continue;
            if(e==null)e=grouped.get(t.key());
            if(e!=null&&!sameRecording(e.track,t))continue;
            if(e==null){
                Evidence alias=byText.get(textKey(t));
                if(alias!=null&&sameRecording(alias.track,t))e=alias;
            }
            if(e==null){e=new Evidence(t);grouped.put(t.key(),e);}
            e.add(c);byVideo.put(t.videoId,e);byText.putIfAbsent(textKey(t),e);
        }
        List<Track> output=new ArrayList<>();
        Map<String,Integer> artists=new HashMap<>();
        Track previous=seed;
        for(int i=0;i<limit;i++) {
            Evidence best=null;double bestScore=-Double.MAX_VALUE;
            for(Evidence e:grouped.values()) {
                Track t=e.track;String artist=norm(t.artist);
                if(usedIds.contains(t.videoId)||usedKeys.contains(t.key())||usedText.contains(textKey(t))) continue;
                int repeats=artists.getOrDefault(artist,0);
                double anchor=cosine(seed.embedding,t.embedding);
                double continuity=cosine(previous.embedding,t.embedding);
                double relevance=e.relevance();
                if(Double.isNaN(anchor)) anchor=relevance;
                if(Double.isNaN(continuity)) continuity=relevance;
                double novelty=profile.known(t)?1-explore:explore;
                double affinity=profile.affinity(t);
                double score=.40*relevance+.22*anchor+.16*affinity+.14*continuity+.08*novelty
                    -.10*Math.min(4,repeats)-.025*Math.min(4,recentArtists.getOrDefault(artist,0))
                    -(artist.equals(norm(previous.artist))?.16:0);
                if(context.mode==Mode.FAMILIAR)score+=.10*affinity;
                if(context.mode==Mode.DISCOVERY)score+=.10*novelty;
                if(context.mode==Mode.STATION_ADAPTIVE&&context.stationMember(t))score+=.14;
                if(score>bestScore || (score==bestScore && best!=null && t.videoId.compareTo(best.track.videoId)<0)) {
                    best=e;bestScore=score;
                }
            }
            if(best==null) break;
            Track t=best.track;output.add(t);remember(t,usedKeys,usedIds,usedText);
            String a=norm(t.artist);artists.put(a,artists.getOrDefault(a,0)+1);previous=t;
        }
        return Collections.unmodifiableList(output);
    }
    private static void remember(Track t,Set<String> keys,Set<String> ids,Set<String> texts) {
        keys.add(t.key());ids.add(t.videoId);texts.add(textKey(t));
    }
    private static String textKey(Track t) { return norm(t.artist)+"|"+norm(t.title)+"|"+t.version; }
    private static double cosine(double[] a,double[] b) {
        if(a==null || b==null || a.length!=b.length || a.length==0 || a.length>4096) return Double.NaN;
        double dot=0,aa=0,bb=0;
        for(int i=0;i<a.length;i++){ if(!Double.isFinite(a[i])||!Double.isFinite(b[i]))return Double.NaN;
            dot+=a[i]*b[i];aa+=a[i]*a[i];bb+=b[i]*b[i]; }
        if(aa==0||bb==0||!Double.isFinite(aa)||!Double.isFinite(bb)||!Double.isFinite(dot))return Double.NaN;
        return unit((1+dot/Math.sqrt(aa)/Math.sqrt(bb))/2);
    }
    private static String safe(String s){return s==null?"":s.trim();}
    private static String norm(String s){
        return Normalizer.normalize(safe(s),Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replaceAll("[\\p{P}\\p{Z}\\s]+"," ").trim();
    }
    private static double unit(double x){return Double.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
}
