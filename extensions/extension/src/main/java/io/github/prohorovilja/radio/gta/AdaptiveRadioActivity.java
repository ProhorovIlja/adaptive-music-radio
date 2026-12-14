package io.github.prohorovilja.radio.gta;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;
import org.json.*;
import radio.adaptive.AdaptiveRadio;
import radio.adaptive.ProviderCatalog;
import radio.adaptive.AndroidJsonTransport;
import radio.adaptive.NativeLink;

/**
 * Explicit, foreground radio builder. Playback, likes and playlists stay in the host app.
 * Feedback here is a separate local ranking preference, never a native account write.
 */
public final class AdaptiveRadioActivity extends Activity {
    private static final String[] MODES={"Balanced","Familiar","Discovery"};
    private EditText artist,title,key,link,listenBrainz;
    private CheckBox avoidRecent,widePool;
    private Spinner mode;
    private SharedPreferences prefs;
    private final AdaptiveRadio.Profile profile=new AdaptiveRadio.Profile();
    private JSONArray feedback=new JSONArray();
    private Thread activeRequest;
    private final List<NativeSongs.Match> stationMatches=new ArrayList<>();
    private String stationName="";

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        prefs=getSharedPreferences("adaptive_radio_profile",MODE_PRIVATE);
        loadFeedback();loadStation();
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(16*getResources().getDisplayMetrics().density);
        form.setPadding(pad,pad,pad,pad);
        TextView header=new TextView(this);header.setText("Adaptive Music Radio");header.setTextSize(26);form.addView(header);
        TextView description=new TextView(this);
        description.setText("Build a new native song queue from YouTube Music radio and optional Last.fm matches. Your current queue stays unchanged until you choose Play.");
        form.addView(description);
        artist=new EditText(this);artist.setSingleLine(true);artist.setHint("Seed artist");
        title=new EditText(this);title.setSingleLine(true);title.setHint("Seed song title");
        artist.setText(getIntent().getStringExtra("artist"));title.setText(getIntent().getStringExtra("title"));
        form.addView(artist);form.addView(title);
        link=new EditText(this);link.setSingleLine(true);link.setHint("Or paste a YouTube Music song link");
        String seedId=getIntent().getStringExtra("seed_id");
        if(NativeLink.validId(seedId))link.setText("https://music.youtube.com/watch?v="+seedId);
        form.addView(link);
        mode=new Spinner(this);
        String[] availableModes=stationMatches.size()<2?MODES:new String[]{
            "Balanced","Familiar","Discovery","Remembered station only","Station + discovery"};
        ArrayAdapter<String> modes=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,availableModes);
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mode.setAdapter(modes);form.addView(mode);
        if(stationMatches.size()>=2){
            mode.setSelection(4);
            TextView station=new TextView(this);station.setText(stationName+" • "+stationMatches.size()+" remembered song IDs");form.addView(station);
            Button choose=new Button(this);choose.setText("Choose station seed");
            choose.setOnClickListener(v->{
                String[] labels=new String[stationMatches.size()];for(int i=0;i<labels.length;i++)labels[i]=stationMatches.get(i).label();
                new AlertDialog.Builder(this).setTitle("Choose station seed").setItems(labels,(d,i)->{
                    NativeSongs.Match m=stationMatches.get(i);link.setText("https://music.youtube.com/watch?v="+m.id);
                    artist.setText(m.artist);title.setText(m.title);
                }).setNegativeButton("Cancel",null).show();
            });form.addView(choose);
        }
        avoidRecent=new CheckBox(this);avoidRecent.setText("Avoid recently opened queue songs");avoidRecent.setChecked(true);form.addView(avoidRecent);
        widePool=new CheckBox(this);widePool.setText("Expand native candidate pool (extra lookup)");widePool.setChecked(false);form.addView(widePool);
        key=new EditText(this);key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint("Optional Last.fm API key (this session only)");key.setSaveEnabled(false);form.addView(key);
        listenBrainz=new EditText(this);listenBrainz.setSingleLine(true);listenBrainz.setHint("Optional public ListenBrainz username");
        listenBrainz.setSaveEnabled(false);form.addView(listenBrainz);
        TextView privacy=new TextView(this);
        privacy.setText("Providing a Last.fm key sends the seed artist and title to Last.fm. A ListenBrainz username requests its public recommendations and MusicBrainz metadata. Native candidates use Morphe's public web search, not your signed-in library.");
        form.addView(privacy);
        Button start=new Button(this);start.setText("Find seed and build radio");
        start.setOnClickListener(v->findSeed());form.addView(start);
        Button reset=new Button(this);reset.setText("Clear local recommendation preferences");
        reset.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Remove only this patch's local preference history? YouTube Music likes will not change.")
            .setPositiveButton("Clear",(d,w)->{profile.clear();feedback=new JSONArray();prefs.edit().remove("feedback").remove("recent_queues").apply();})
            .setNegativeButton("Cancel",null).show());form.addView(reset);
        Button back=new Button(this);back.setText("Back");back.setOnClickListener(v->finish());form.addView(back);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);setContentView(scroll);
    }
    private void loadStation(){
        Intent i=getIntent();stationName=i.getStringExtra("station_name");if(stationName==null)stationName="";
        ArrayList<String> ids=i.getStringArrayListExtra("station_ids"),artists=i.getStringArrayListExtra("station_artists"),
            titles=i.getStringArrayListExtra("station_titles");
        if(ids==null||artists==null||titles==null||ids.size()!=artists.size()||ids.size()!=titles.size()||ids.size()>100)return;
        Set<String> seen=new HashSet<>();
        for(int n=0;n<ids.size();n++){
            String id=ids.get(n),a=artists.get(n),t=titles.get(n);
            if(NativeLink.validId(id)&&a!=null&&t!=null&&!a.trim().isEmpty()&&!t.trim().isEmpty()
                &&a.length()<=300&&t.length()<=300&&seen.add(id))stationMatches.add(new NativeSongs.Match(id,t,a,"",0));
        }
    }
    private void findSeed(){
        String a=artist.getText().toString().trim(),t=title.getText().toString().trim();
        String pasted=link.getText().toString().trim();
        String id=NativeLink.videoId(pasted);
        if(!pasted.isEmpty()&&id==null){message("Paste one valid YouTube song link.");return;}
        if(id==null&&(a.isEmpty()||t.isEmpty()||a.length()>300||t.length()>300)){
            Toast.makeText(this,"Enter the artist and song title, or a song link.",Toast.LENGTH_SHORT).show();return;
        }
        int choice=mode.getSelectedItemPosition();
        boolean stationMode=choice==3||choice==4;
        if(!NativeSongs.available()&&choice!=3){
            new AlertDialog.Builder(this).setMessage("Morphe's native web music adapter is unavailable in this build. No queue was changed.")
                .setPositiveButton("Close",null).show();return;
        }
        String apiKey=key.getText().toString().trim();
        String lb=listenBrainz.getText().toString().trim();
        if(lb.length()>128||apiKey.length()>128){message("Provider input is too long.");return;}
        boolean expand=widePool.isChecked();
        List<AdaptiveRadio.Track> recent=avoidRecent.isChecked()?loadRecent():Collections.emptyList();
        if(stationMode){
            NativeSongs.Match selected=null;
            for(NativeSongs.Match m:stationMatches)if(m.id.equals(id)){selected=m;break;}
            if(selected==null){message("Choose a remembered song from this station as the seed.");return;}
            NativeSongs.Match stationSeed=selected;
            // Faithful mode does not request external candidates, even if provider fields are set.
            if(choice==3){build(stationSeed,"","",choice,null,false,recent);return;}
            build(stationSeed,apiKey,lb,choice,null,expand,recent);return;
        }
        if(id!=null){
            request("Read shared song",()->{
                NativeSongs.RadioPage page=NativeSongs.radioPage(id);
                return ()->{
                    if(page.seed==null){message("The native radio response did not identify this song. Enter its artist and title instead.");return;}
                    new AlertDialog.Builder(this).setTitle("Build radio from "+page.seed.label())
                        .setPositiveButton("Build",(d,w)->build(page.seed,apiKey,lb,choice,page,expand,recent))
                        .setNegativeButton("Cancel",null).show();
                };
            },()->message("Could not read the shared song. Try artist and title."));
            return;
        }
        request("Find seed",()->{
            List<NativeSongs.Match> matches=NativeSongs.find(a,t);
            return ()->{
                if(matches.isEmpty()){message("No exact seed match. Check artist and title.");return;}
                String[] labels=new String[matches.size()];
                for(int i=0;i<labels.length;i++)labels[i]=matches.get(i).label()+" ["+matches.get(i).id+"]";
                new AlertDialog.Builder(this).setTitle("Choose the seed recording")
                    .setItems(labels,(d,i)->build(matches.get(i),apiKey,lb,choice,null,expand,recent))
                    .setNegativeButton("Cancel",null).show();
            };
        },()->message("Seed lookup failed. Native playback was not changed."));
    }
    private static AdaptiveRadio.Track track(NativeSongs.Match m){
        // Metadata and ID from music results; server playback/region checks remain authoritative.
        return new AdaptiveRadio.Track(m.id,m.artist,m.title,"","",m.seconds,true,.90,null);
    }
    private void build(NativeSongs.Match selected,String apiKey,String lb,int choice,NativeSongs.RadioPage prefetched,
                       boolean expand,List<AdaptiveRadio.Track> recent){
        request("Build recommendations",()->{
            AdaptiveRadio.Track seed=track(selected);
            List<AdaptiveRadio.Candidate> candidates=new ArrayList<>();
            int nativeCount=0,externalCount=0;
            List<AdaptiveRadio.Track> curated=new ArrayList<>();
            if(choice==3||choice==4)for(NativeSongs.Match m:stationMatches){
                AdaptiveRadio.Track t=track(m);curated.add(t);
                candidates.add(new AdaptiveRadio.Candidate(t,AdaptiveRadio.Source.STATION,15,Double.NaN));
            }
            if(choice!=3)try{
                List<NativeSongs.Match> primary=prefetched!=null?prefetched.candidates:NativeSongs.radio(selected.id);
                Set<String> seen=new HashSet<>();seen.add(selected.id);
                for(NativeSongs.Match m:primary){
                    if(seen.add(m.id))candidates.add(new AdaptiveRadio.Candidate(track(m),AdaptiveRadio.Source.NATIVE,++nativeCount,Double.NaN));
                }
                // A related-song expansion stays a single NATIVE source. It gets a lower rank
                // than the seed's own radio to avoid artificial source agreement and drift.
                if(expand&&!primary.isEmpty()&&!Thread.currentThread().isInterrupted()){
                    NativeSongs.Match anchor=primary.get(0);
                    for(NativeSongs.Match m:NativeSongs.radio(anchor.id)){
                        if(nativeCount>=100)break;
                        if(seen.add(m.id))candidates.add(new AdaptiveRadio.Candidate(track(m),AdaptiveRadio.Source.NATIVE,++nativeCount+20,Double.NaN));
                    }
                }
            }catch(Exception|LinkageError e){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            }
            if(!apiKey.isEmpty()&&!Thread.currentThread().isInterrupted()){
                long deadline=System.nanoTime()+20_000_000_000L;
                try{
                    List<ProviderCatalog.Hint> hints=ProviderCatalog.lastFm(new AndroidJsonTransport(deadline),seed,apiKey,12);
                    for(ProviderCatalog.Hint h:hints){
                        if(Thread.currentThread().isInterrupted()||System.nanoTime()-deadline>=0)break;
                        try{
                            List<NativeSongs.Match> matches=NativeSongs.find(h.artist,h.title);
                            if(matches.size()==1){
                                candidates.add(new AdaptiveRadio.Candidate(track(matches.get(0)),h.source,h.rank,h.score));
                                externalCount++;
                            }
                        }catch(Exception|LinkageError ex){if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
                    }
                }catch(Exception|LinkageError ex){if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
            }
            if(!lb.isEmpty()&&!Thread.currentThread().isInterrupted()){
                long deadline=System.nanoTime()+25_000_000_000L;
                AndroidJsonTransport transport=new AndroidJsonTransport(deadline);
                try{
                    for(ProviderCatalog.Hint hint:ProviderCatalog.listenBrainz(transport,lb,6)){
                        if(Thread.currentThread().isInterrupted()||System.nanoTime()-deadline>=0)break;
                        try{
                            ProviderCatalog.RecordingMetadata meta=ProviderCatalog.musicBrainzRecording(transport,hint.mbid);
                            if(meta==null)continue;
                            List<NativeSongs.Match> matches=NativeSongs.find(meta.artist,meta.title);
                            List<NativeSongs.Match> durationMatches=new ArrayList<>();
                            for(NativeSongs.Match m:matches)if(m.seconds>0&&Math.abs(m.seconds-meta.seconds)<=
                                Math.max(5,meta.seconds*.035))durationMatches.add(m);
                            if(durationMatches.size()==1){
                                // Do not assign the provider MBID to a YouTube ID merely from metadata.
                                // This is a conservative candidate, not an independently proven master.
                                candidates.add(new AdaptiveRadio.Candidate(track(durationMatches.get(0)),hint.source,hint.rank+15,Double.NaN));
                                externalCount++;
                            }
                        }catch(Exception|LinkageError e){if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
                    }
                }catch(Exception|LinkageError e){if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
            }
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            AdaptiveRadio.Mode selectedMode=choice==1?AdaptiveRadio.Mode.FAMILIAR:
                choice==2?AdaptiveRadio.Mode.DISCOVERY:choice==3?AdaptiveRadio.Mode.STATION_FAITHFUL:
                choice==4?AdaptiveRadio.Mode.STATION_ADAPTIVE:AdaptiveRadio.Mode.BALANCED;
            List<AdaptiveRadio.Track> ranked=AdaptiveRadio.rank(seed,candidates,profile,
                Collections.emptyList(),24,.45,new AdaptiveRadio.Context(selectedMode,recent,curated));
            int n=nativeCount,e=externalCount;
            return ()->showResults(seed,ranked,n,e,choice==3);
        },()->message("Recommendation lookup failed. Try the ordinary native song radio instead."));
    }
    private void showResults(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked,int nativeCount,int externalCount,boolean faithful){
        if(ranked.isEmpty()){
            if(faithful){message("No additional remembered station recordings match the filters. Disable recent exclusions or remember more songs.");return;}
            new AlertDialog.Builder(this).setTitle("No ranked candidates").setMessage("Open YouTube Music's standard radio instead?")
                .setPositiveButton("Native radio",(d,w)->openNative("https://music.youtube.com/watch?v="+seed.videoId+"&list=RDAMVM"+seed.videoId))
                .setNegativeButton("Cancel",null).show();return;
        }
        String[] labels=new String[ranked.size()];
        for(int i=0;i<labels.length;i++){AdaptiveRadio.Track t=ranked.get(i);labels[i]=t.artist+" — "+t.title;}
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle((faithful?"Remembered station: ":"Radio: ")+ranked.size()+" songs • "+nativeCount+" native / "+externalCount+" external candidates")
            .setItems(labels,(d,i)->songActions(seed,ranked,i,nativeCount,externalCount,faithful))
            .setPositiveButton("Play ranked queue",(d,w)->playQueue(seed,ranked));
        if(!faithful)dialog.setNeutralButton("Native radio",(d,w)->openNative("https://music.youtube.com/watch?v="+seed.videoId+"&list=RDAMVM"+seed.videoId));
        dialog.setNegativeButton("Cancel",null).show();
    }
    private void songActions(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked,int index,int n,int e,boolean faithful){
        AdaptiveRadio.Track t=ranked.get(index);
        new AlertDialog.Builder(this).setTitle(t.artist+" — "+t.title)
            .setItems(new String[]{"Open individual song in YouTube Music","Prefer in local recommendations","Avoid in local recommendations"},(d,i)->{
                if(i==0){openNative("https://music.youtube.com/watch?v="+t.videoId);return;}
                record(t,i==1?AdaptiveRadio.Feedback.LIKE:AdaptiveRadio.Feedback.DISLIKE);
                List<AdaptiveRadio.Track> revised=new ArrayList<>(ranked);
                if(i==2)revised.remove(t);
                showResults(seed,revised,n,e,faithful);
            }).setNegativeButton("Back",(d,w)->showResults(seed,ranked,n,e,faithful)).show();
    }
    private void playQueue(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked){
        request("Prepare native queue",()->{
            Set<String> ids=new LinkedHashSet<>();ids.add(seed.videoId);
            for(AdaptiveRadio.Track t:ranked)if(ids.size()<25)ids.add(t.videoId);
            String url=NativeSongs.queueUrl(new ArrayList<>(ids));
            return ()->new AlertDialog.Builder(this).setMessage("Open "+ids.size()+" individual song IDs in YouTube Music? Use the native Like and Save controls after playback starts.")
                .setPositiveButton("Play",(d,w)->{if(openNative(url))rememberQueue(seed,ranked);}).setNegativeButton("Cancel",null).show();
        },()->message("Could not create a native temporary queue. Your existing queue was not modified."));
    }
    private boolean openNative(String url){
        try{
            Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(getPackageName());
            android.content.pm.ResolveInfo info=getPackageManager().resolveActivity(intent,0);
            if(info==null||info.activityInfo==null||getClass().getName().equals(info.activityInfo.name))throw new IllegalStateException();
            startActivity(intent);finish();return true;
        }catch(RuntimeException ex){message("This YouTube Music version did not accept the native playback link.");return false;}
    }
    private List<AdaptiveRadio.Track> loadRecent(){
        List<AdaptiveRadio.Track> result=new ArrayList<>();
        try{
            JSONArray arr=new JSONArray(prefs.getString("recent_queues","[]"));
            for(int i=0;i<Math.min(arr.length(),75);i++){
                JSONObject o=arr.getJSONObject(i);
                AdaptiveRadio.Track t=new AdaptiveRadio.Track(o.getString("id"),o.getString("artist"),o.getString("title"),"","",0,true,.90,null);
                if(t.playable())result.add(t);
            }
        }catch(Exception ignored){}
        return result;
    }
    private void rememberQueue(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked){
        // Records only queue IDs handed to the native player, not proof of listening.
        List<AdaptiveRadio.Track> all=new ArrayList<>();all.add(seed);all.addAll(ranked);all.addAll(loadRecent());
        JSONArray arr=new JSONArray();Set<String> seen=new HashSet<>();
        try{
            for(AdaptiveRadio.Track t:all){
                if(arr.length()>=75)break;
                if(seen.add(t.videoId))arr.put(new JSONObject().put("id",t.videoId).put("artist",t.artist).put("title",t.title));
            }
            prefs.edit().putString("recent_queues",arr.toString()).apply();
        }catch(JSONException ignored){}
    }
    private void loadFeedback(){
        try{
            profile.clear();
            feedback=new JSONArray(prefs.getString("feedback","[]"));
            int from=Math.max(0,feedback.length()-300);
            for(int i=from;i<feedback.length();i++){
                JSONObject o=feedback.getJSONObject(i);
                AdaptiveRadio.Track t=new AdaptiveRadio.Track(o.getString("id"),o.getString("artist"),o.getString("title"),"","",0,true,.90,null);
                if(t.playable())profile.observe(t,AdaptiveRadio.Feedback.valueOf(o.getString("feedback")));
            }
        }catch(Exception e){feedback=new JSONArray();profile.clear();}
    }
    private void record(AdaptiveRadio.Track t,AdaptiveRadio.Feedback f){
        try{
            JSONObject row=new JSONObject().put("id",t.videoId).put("artist",t.artist).put("title",t.title).put("feedback",f.name());
            JSONArray updated=new JSONArray();
            for(int i=Math.max(0,feedback.length()-299);i<feedback.length();i++){
                JSONObject old=feedback.optJSONObject(i);
                if(old!=null&&!t.videoId.equals(old.optString("id")))updated.put(old);
            }
            updated.put(row);feedback=updated;
            prefs.edit().putString("feedback",feedback.toString()).apply();
            loadFeedback();
        }catch(JSONException ex){message("Could not save local preference.");}
    }
    private interface Work{Runnable run()throws Exception;}
    private void request(String label,Work work,Runnable failure){
        AlertDialog loading=new AlertDialog.Builder(this).setTitle(label)
            .setMessage("This request is only for the radio you selected. Cancel to leave playback unchanged.")
            .setNegativeButton("Cancel",null).create();loading.show();
        Thread thread=new Thread(()->{
            Runnable result;
            try{result=work.run();}catch(Exception|LinkageError e){result=failure;}
            Runnable action=result;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||!loading.isShowing())return;
                loading.dismiss();action.run();
            });
        },"adaptive-radio-request");
        if(activeRequest!=null)activeRequest.interrupt();
        activeRequest=thread;
        loading.setOnCancelListener(d->thread.interrupt());
        loading.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{thread.interrupt();loading.dismiss();});
        thread.start();
    }
    @Override protected void onDestroy(){if(activeRequest!=null)activeRequest.interrupt();super.onDestroy();}
    private void message(String text){new AlertDialog.Builder(this).setMessage(text).setPositiveButton("OK",null).show();}
}
