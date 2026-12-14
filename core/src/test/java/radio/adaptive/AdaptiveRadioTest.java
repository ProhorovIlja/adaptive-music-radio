package radio.adaptive;

import java.util.*;

public final class AdaptiveRadioTest {
    private static int passed;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);passed++;}
    static AdaptiveRadio.Track t(String id,String artist,String title,String rec,String version,double conf){
        return new AdaptiveRadio.Track(id,artist,title,rec,version,180,true,conf,new double[]{1,0});
    }
    static AdaptiveRadio.Candidate c(AdaptiveRadio.Track t,AdaptiveRadio.Source s,int rank){
        return new AdaptiveRadio.Candidate(t,s,rank,.9);
    }
    public static void main(String[] args) {
        AdaptiveRadio.Track seed=t("abcdefghijk","A","Seed","r0","studio",1);
        AdaptiveRadio.Track a=t("abcdefghij1","B","One","r1","studio",1);
        AdaptiveRadio.Track dup=t("abcdefghij2","B","One","r1","studio",1);
        AdaptiveRadio.Track wrong=t("abcdefghij3","B","One","r1","live",1);
        AdaptiveRadio.Track b=t("abcdefghij4","C","Two","r2","studio",1);
        AdaptiveRadio.Track low=t("abcdefghij5","D","Three","r3","studio",.5);
        AdaptiveRadio.Profile p=new AdaptiveRadio.Profile();
        List<AdaptiveRadio.Candidate> input=Arrays.asList(c(seed,AdaptiveRadio.Source.NATIVE,1),
            c(a,AdaptiveRadio.Source.NATIVE,2),c(dup,AdaptiveRadio.Source.LAST_FM,1),
            c(b,AdaptiveRadio.Source.NATIVE,3),c(low,AdaptiveRadio.Source.AUDIO,1));
        List<AdaptiveRadio.Track> result=AdaptiveRadio.rank(seed,input,p,Collections.emptyList(),10,.4);
        check(result.size()==2,"seed, duplicate and low confidence excluded");
        check(result.get(0).key().equals(a.key()),"multi-provider agreement");
        check(AdaptiveRadio.sameRecording(a,dup),"recording match");
        check(!AdaptiveRadio.sameRecording(a,wrong),"version mismatch");
        check(!AdaptiveRadio.sameRecording(a,low),"unreliable match");
        p.observe(a,AdaptiveRadio.Feedback.DISLIKE);
        check(AdaptiveRadio.rank(seed,input,p,Collections.emptyList(),10,.4).size()==1,"dislike excludes duplicate");
        p.observe(a,AdaptiveRadio.Feedback.LIKE);
        check(AdaptiveRadio.rank(seed,input,p,Collections.singletonList(a),10,.4).size()==1,"protected recording");
        check(!AdaptiveRadio.radio(null)&&!AdaptiveRadio.radio("PLabc")&&AdaptiveRadio.radio("RDabc"),"radio gate");
        RadioSession session=new RadioSession();
        RadioSession.Snapshot snapshot=new RadioSession.Snapshot("RDabc",seed.videoId,1,Collections.singletonList(a));
        check(session.start(snapshot)==null,"disabled by default");
        session.setEnabled(true);
        RadioSession.Request req=session.start(snapshot);
        final int[] writes={0};
        RadioSession.Queue q=new RadioSession.Queue(){
            public RadioSession.Snapshot snapshot(){return snapshot;}
            public boolean appendIfUnchanged(RadioSession.Snapshot e,List<AdaptiveRadio.Track> add){
                writes[0]++;return e==snapshot && add.size()==1 && add.get(0).videoId.equals(b.videoId);
            }
        };
        check(session.apply(req,q,Arrays.asList(a,b,b)),"safe append");
        check(!session.apply(req,q,Arrays.asList(b))&&writes[0]==1,"single-use request");
        RadioSession.Request old=session.start(snapshot);
        session.start(snapshot);
        check(!session.apply(old,q,Arrays.asList(b)),"superseded request");
        session.setEnabled(false);
        check(session.start(snapshot)==null,"disable");
        System.out.println("PASS "+passed+" assertions");
    }
}
