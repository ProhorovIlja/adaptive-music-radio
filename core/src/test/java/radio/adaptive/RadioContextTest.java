package radio.adaptive;

import java.util.*;

public final class RadioContextTest {
    private static int passed;
    private static void check(boolean b,String label){if(!b)throw new AssertionError(label);passed++;}
    private static AdaptiveRadio.Track track(String id,String artist,String title,String mbid,String version){
        return new AdaptiveRadio.Track(id,artist,title,mbid,version,180,true,.99,null);
    }
    private static AdaptiveRadio.Candidate c(AdaptiveRadio.Track t,AdaptiveRadio.Source s,int rank){
        return new AdaptiveRadio.Candidate(t,s,rank,.85);
    }
    private static List<AdaptiveRadio.Track> rank(AdaptiveRadio.Track seed,List<AdaptiveRadio.Candidate> input,
        AdaptiveRadio.Profile profile,AdaptiveRadio.Mode mode,List<AdaptiveRadio.Track> recent,List<AdaptiveRadio.Track> station){
        return AdaptiveRadio.rank(seed,input,profile,Collections.emptyList(),10,.4,
            new AdaptiveRadio.Context(mode,recent,station));
    }
    public static void main(String[] args){
        AdaptiveRadio.Track seed=track("abcdefghijk","A","Seed","","studio");
        AdaptiveRadio.Track a=track("abcdefghij1","B","One","r1","studio");
        AdaptiveRadio.Track alias=track("abcdefghij2","B","One","","studio");
        AdaptiveRadio.Track confirmed=track("abcdefghij3","B","One","r1","studio");
        AdaptiveRadio.Track live=track("abcdefghij4","B","One","r2","live");
        AdaptiveRadio.Track b=track("abcdefghij5","C","Two","","studio");
        AdaptiveRadio.Track c=track("abcdefghij6","B","Three","","studio");
        AdaptiveRadio.Track d=track("abcdefghij7","B","Four","","studio");
        AdaptiveRadio.Profile profile=new AdaptiveRadio.Profile();
        List<AdaptiveRadio.Candidate> input=Arrays.asList(c(a,AdaptiveRadio.Source.NATIVE,1),
            c(alias,AdaptiveRadio.Source.LAST_FM,1),c(b,AdaptiveRadio.Source.NATIVE,2),
            c(live,AdaptiveRadio.Source.NATIVE,3),c(c,AdaptiveRadio.Source.NATIVE,4),c(d,AdaptiveRadio.Source.NATIVE,5));
        List<AdaptiveRadio.Track> result=rank(seed,input,profile,AdaptiveRadio.Mode.BALANCED,
            Collections.emptyList(),Collections.emptyList());
        check(result.size()==5,"metadata aliases deduplicate without collapsing different versions");
        check(result.get(0).videoId.equals(a.videoId),"provider evidence merges and preserves recording ID");
        check(rank(seed,input,profile,AdaptiveRadio.Mode.STATION_FAITHFUL,
            Collections.emptyList(),Collections.emptyList()).isEmpty(),"empty station fails closed");
        List<AdaptiveRadio.Track> faithful=rank(seed,input,profile,AdaptiveRadio.Mode.STATION_FAITHFUL,
            Collections.emptyList(),Collections.singletonList(confirmed));
        check(faithful.size()==1&&faithful.get(0).videoId.equals(a.videoId),"shared recording ID qualifies");
        check(rank(seed,Collections.singletonList(c(alias,AdaptiveRadio.Source.NATIVE,1)),profile,
            AdaptiveRadio.Mode.STATION_FAITHFUL,Collections.emptyList(),Collections.singletonList(a)).isEmpty(),
            "metadata-only match cannot cross strict station boundary");
        check(rank(seed,input,profile,AdaptiveRadio.Mode.BALANCED,Collections.singletonList(a),
            Collections.emptyList()).stream().noneMatch(t->t.title.equals("One")&&t.version.equals("studio")),
            "recent recording and its alias excluded");
        check(rank(seed,Arrays.asList(c(a,AdaptiveRadio.Source.NATIVE,1),c(c,AdaptiveRadio.Source.NATIVE,2),
            c(d,AdaptiveRadio.Source.NATIVE,3)),profile,AdaptiveRadio.Mode.BALANCED,
            Collections.emptyList(),Collections.emptyList()).size()==3,"artist diversity never starves single-artist radio");
        profile.observe(a,AdaptiveRadio.Feedback.DISLIKE);
        check(rank(seed,input,profile,AdaptiveRadio.Mode.BALANCED,Collections.emptyList(),
            Collections.emptyList()).stream().noneMatch(t->t.title.equals("One")&&t.version.equals("studio")),
            "disliked recording aliases remain excluded");
        System.out.println("PASS "+passed+" context assertions");
    }
}
