package radio.adaptive;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Transaction boundary for a native queue bridge. No timers or network calls. */
public final class RadioSession {
    public interface Queue {
        // All operations must run on the native queue's owner executor.
        Snapshot snapshot();
        // Must atomically verify expected snapshot before adding. Never remove any items.
        boolean appendIfUnchanged(Snapshot expected, List<AdaptiveRadio.Track> additions);
    }
    public static final class Snapshot {
        public final String playlistId, currentVideoId;
        public final long generation;
        public final List<AdaptiveRadio.Track> protectedTracks;
        public Snapshot(String playlistId,String currentVideoId,long generation,
                        Collection<AdaptiveRadio.Track> protectedTracks) {
            this.playlistId=playlistId;this.currentVideoId=currentVideoId;this.generation=generation;
            this.protectedTracks=Collections.unmodifiableList(new ArrayList<>(protectedTracks));
        }
        public boolean sameSession(Snapshot other) {
            return other!=null && generation==other.generation &&
                Objects.equals(playlistId,other.playlistId) && Objects.equals(currentVideoId,other.currentVideoId);
        }
    }
    public static final class Request {
        public final long token;
        public final Snapshot snapshot;
        private Request(long token,Snapshot snapshot){this.token=token;this.snapshot=snapshot;}
    }
    private final AtomicLong epoch=new AtomicLong();
    private volatile boolean enabled;
    public synchronized void setEnabled(boolean enabled){this.enabled=enabled;epoch.incrementAndGet();}
    public synchronized Request start(Snapshot snapshot) {
        if(!enabled || snapshot==null || !AdaptiveRadio.radio(snapshot.playlistId)) return null;
        return new Request(epoch.incrementAndGet(),snapshot);
    }
    /** Call on the queue owner executor. A stale response never touches the queue. */
    public synchronized boolean apply(Request request,Queue queue,List<AdaptiveRadio.Track> ranked) {
        if(!enabled||request==null||ranked==null||request.token!=epoch.get())return false;
        Snapshot live=queue.snapshot();
        if(!request.snapshot.sameSession(live)||!AdaptiveRadio.radio(live.playlistId))return false;
        Set<String> ids=new HashSet<>(),keys=new HashSet<>();
        ids.add(live.currentVideoId);
        for(AdaptiveRadio.Track t:live.protectedTracks){ids.add(t.videoId);keys.add(t.key());}
        List<AdaptiveRadio.Track> additions=new ArrayList<>();
        for(AdaptiveRadio.Track t:ranked) {
            if(additions.size()>=5)break;
            if(t.playable()&&!ids.contains(t.videoId)&&!keys.contains(t.key())){
                ids.add(t.videoId);keys.add(t.key());additions.add(t);
            }
        }
        epoch.incrementAndGet();
        return !additions.isEmpty() && queue.appendIfUnchanged(live,Collections.unmodifiableList(additions));
    }
}
