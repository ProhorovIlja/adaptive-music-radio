package radio.adaptive;

import java.util.*;

public final class ProviderCatalogTest {
    private static int passed;
    private static void check(boolean b,String label){if(!b)throw new AssertionError(label);passed++;}
    private static Map<String,Object> m(Object... entries){
        Map<String,Object> r=new HashMap<>();
        for(int i=0;i<entries.length;i+=2)r.put((String)entries[i],entries[i+1]);
        return r;
    }
    public static void main(String[] args)throws Exception{
        String mbid="526bd613-fddd-4bd6-9137-ab709ac74cab";
        AdaptiveRadio.Track seed=new AdaptiveRadio.Track("abcdefghijk","A & B","One + Two","",
            "",180,true,1,null);
        int[] calls={0};
        ProviderCatalog.JsonTransport lastFm=url->{
            calls[0]++;
            check(url.startsWith("https://ws.audioscrobbler.com/2.0/?"),"Last.fm host");
            check(url.contains("artist=A+%26+B")&&url.contains("track=One+%2B+Two"),"query encoding");
            return m("similartracks",m("track",Arrays.asList(
                m("artist",m("name","C"),"name","Three","mbid",mbid,"match","0.91"),
                m("artist",m("name",""),"name","Bad"))));
        };
        check(ProviderCatalog.lastFm(lastFm,seed,"",5).isEmpty()&&calls[0]==0,"opt-in");
        List<ProviderCatalog.Hint> hints=ProviderCatalog.lastFm(lastFm,seed,"fake",5);
        check(hints.size()==1&&hints.get(0).score==.91,"Last.fm parsing");
        ProviderCatalog.JsonTransport lb=url->{
            check(url.contains("/user/a%20b%2Fc/recording?count=5"),"path encoding");
            return m("payload",m("mbids",Arrays.asList(m("recording_mbid",mbid,"score",9.1),
                m("recording_mbid","not-a-uuid"))));
        };
        List<ProviderCatalog.Hint> l=ProviderCatalog.listenBrainz(lb,"a b/c",5);
        check(l.size()==1&&Double.isNaN(l.get(0).score),"ListenBrainz rank only");
        AdaptiveRadio.Track good=new AdaptiveRadio.Track("abcdefghij1","C","Three",mbid,"studio",180,true,.99,null);
        AdaptiveRadio.Track duplicate=new AdaptiveRadio.Track("abcdefghij2","C","Three",mbid,"studio",180,true,.99,null);
        long deadline=System.nanoTime()+10000000000L;
        check(ProviderCatalog.resolve(hints,h->Collections.singletonList(good),5,deadline).size()==1,"resolved");
        check(ProviderCatalog.resolve(hints,h->Arrays.asList(good,duplicate),5,deadline).isEmpty(),"ambiguous");
        check(ProviderCatalog.resolve(l,h->Collections.singletonList(good),5,deadline).size()==1,"MBID only");
        check(ProviderCatalog.resolve(l,h->Collections.singletonList(seed),5,deadline).isEmpty(),"wrong MBID");
        check(ProviderCatalog.resolve(hints,h->{throw new java.io.IOException();},5,deadline).isEmpty(),"failure isolation");
        check(ProviderCatalog.resolve(hints,h->{throw new AssertionError();},5,System.nanoTime()-1).isEmpty(),"deadline");
        System.out.println("PASS "+passed+" provider assertions");
    }
}
