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

/**
 * Explicit, foreground radio builder. Playback, likes and playlists stay in the host app.
 * Feedback here is a separate local ranking preference, never a native account write.
 */
public final class AdaptiveRadioActivity extends Activity {
    private static final String[] MODES={"Balanced","Familiar","Discovery"};
    private EditText artist,title,key;
    private Spinner mode;
    private SharedPreferences prefs;
    private final AdaptiveRadio.Profile profile=new AdaptiveRadio.Profile();
    private JSONArray feedback=new JSONArray();

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        prefs=getSharedPreferences("adaptive_radio_profile",MODE_PRIVATE);
        loadFeedback();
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
        mode=new Spinner(this);
        ArrayAdapter<String> modes=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,MODES);
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mode.setAdapter(modes);form.addView(mode);
        key=new EditText(this);key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint("Optional Last.fm API key (this session only)");key.setSaveEnabled(false);form.addView(key);
        TextView privacy=new TextView(this);
        privacy.setText("Providing a Last.fm key sends the seed artist and title to Last.fm. Native candidate requests use Morphe's public web music search, not your signed-in library.");
        form.addView(privacy);
        Button start=new Button(this);start.setText("Find seed and build radio");
        start.setOnClickListener(v->findSeed());form.addView(start);
        Button reset=new Button(this);reset.setText("Clear local recommendation preferences");
        reset.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Remove only this patch's local preference history? YouTube Music likes will not change.")
            .setPositiveButton("Clear",(d,w)->{profile.clear();feedback=new JSONArray();prefs.edit().remove("feedback").apply();})
            .setNegativeButton("Cancel",null).show());form.addView(reset);
        Button back=new Button(this);back.setText("Back");back.setOnClickListener(v->finish());form.addView(back);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);setContentView(scroll);
    }
    private void findSeed(){
        String a=artist.getText().toString().trim(),t=title.getText().toString().trim();
        if(a.isEmpty()||t.isEmpty()||a.length()>300||t.length()>300){
            Toast.makeText(this,"Enter the artist and song title.",Toast.LENGTH_SHORT).show();return;
        }
        if(!NativeSongs.available()){
            new AlertDialog.Builder(this).setMessage("Morphe's native web music adapter is unavailable in this build. No queue was changed.")
                .setPositiveButton("Close",null).show();return;
        }
        String apiKey=key.getText().toString().trim();
        int choice=mode.getSelectedItemPosition();
        request("Find seed",()->{
            List<NativeSongs.Match> matches=NativeSongs.find(a,t);
            return ()->{
                if(matches.isEmpty()){message("No exact seed match. Check artist and title.");return;}
                String[] labels=new String[matches.size()];
                for(int i=0;i<labels.length;i++)labels[i]=matches.get(i).label()+" ["+matches.get(i).id+"]";
                new AlertDialog.Builder(this).setTitle("Choose the seed recording")
                    .setItems(labels,(d,i)->build(matches.get(i),apiKey,choice))
                    .setNegativeButton("Cancel",null).show();
            };
        },()->message("Seed lookup failed. Native playback was not changed."));
    }
    private static AdaptiveRadio.Track track(NativeSongs.Match m){
        // Metadata and ID from music results; server playback/region checks remain authoritative.
        return new AdaptiveRadio.Track(m.id,m.artist,m.title,"","",0,true,.90,null);
    }
    private void build(NativeSongs.Match selected,String apiKey,int choice){
        request("Build recommendations",()->{
            AdaptiveRadio.Track seed=track(selected);
            List<AdaptiveRadio.Candidate> candidates=new ArrayList<>();
            int nativeCount=0,externalCount=0;
            try{
                for(NativeSongs.Match m:NativeSongs.radio(selected.id)){
                    candidates.add(new AdaptiveRadio.Candidate(track(m),AdaptiveRadio.Source.NATIVE,++nativeCount,Double.NaN));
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
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            AdaptiveRadio.Mode selectedMode=choice==1?AdaptiveRadio.Mode.FAMILIAR:
                choice==2?AdaptiveRadio.Mode.DISCOVERY:AdaptiveRadio.Mode.BALANCED;
            List<AdaptiveRadio.Track> ranked=AdaptiveRadio.rank(seed,candidates,profile,
                Collections.emptyList(),24,.45,new AdaptiveRadio.Context(selectedMode,Collections.emptyList(),Collections.emptyList()));
            int n=nativeCount,e=externalCount;
            return ()->showResults(seed,ranked,n,e);
        },()->message("Recommendation lookup failed. Try the ordinary native song radio instead."));
    }
    private void showResults(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked,int nativeCount,int externalCount){
        if(ranked.isEmpty()){
            new AlertDialog.Builder(this).setTitle("No ranked candidates").setMessage("Open YouTube Music's standard radio instead?")
                .setPositiveButton("Native radio",(d,w)->openNative("https://music.youtube.com/watch?v="+seed.videoId+"&list=RDAMVM"+seed.videoId))
                .setNegativeButton("Cancel",null).show();return;
        }
        String[] labels=new String[ranked.size()];
        for(int i=0;i<labels.length;i++){AdaptiveRadio.Track t=ranked.get(i);labels[i]=t.artist+" — "+t.title;}
        new AlertDialog.Builder(this).setTitle("Radio: "+ranked.size()+" songs • "+nativeCount+" native / "+externalCount+" external candidates")
            .setItems(labels,(d,i)->songActions(seed,ranked,i,nativeCount,externalCount))
            .setPositiveButton("Play ranked queue",(d,w)->playQueue(seed,ranked))
            .setNeutralButton("Native radio",(d,w)->openNative("https://music.youtube.com/watch?v="+seed.videoId+"&list=RDAMVM"+seed.videoId))
            .setNegativeButton("Cancel",null).show();
    }
    private void songActions(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked,int index,int n,int e){
        AdaptiveRadio.Track t=ranked.get(index);
        new AlertDialog.Builder(this).setTitle(t.artist+" — "+t.title)
            .setItems(new String[]{"Open individual song in YouTube Music","Prefer in local recommendations","Avoid in local recommendations"},(d,i)->{
                if(i==0){openNative("https://music.youtube.com/watch?v="+t.videoId);return;}
                record(t,i==1?AdaptiveRadio.Feedback.LIKE:AdaptiveRadio.Feedback.DISLIKE);
                List<AdaptiveRadio.Track> revised=new ArrayList<>(ranked);
                if(i==2)revised.remove(t);
                showResults(seed,revised,n,e);
            }).setNegativeButton("Back",(d,w)->showResults(seed,ranked,n,e)).show();
    }
    private void playQueue(AdaptiveRadio.Track seed,List<AdaptiveRadio.Track> ranked){
        request("Prepare native queue",()->{
            Set<String> ids=new LinkedHashSet<>();ids.add(seed.videoId);
            for(AdaptiveRadio.Track t:ranked)if(ids.size()<25)ids.add(t.videoId);
            String url=NativeSongs.queueUrl(new ArrayList<>(ids));
            return ()->new AlertDialog.Builder(this).setMessage("Open "+ids.size()+" individual song IDs in YouTube Music? Use the native Like and Save controls after playback starts.")
                .setPositiveButton("Play",(d,w)->openNative(url)).setNegativeButton("Cancel",null).show();
        },()->message("Could not create a native temporary queue. Your existing queue was not modified."));
    }
    private void openNative(String url){
        try{
            Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(getPackageName());
            android.content.pm.ResolveInfo info=getPackageManager().resolveActivity(intent,0);
            if(info==null||info.activityInfo==null||getClass().getName().equals(info.activityInfo.name))throw new IllegalStateException();
            startActivity(intent);finish();
        }catch(RuntimeException ex){message("This YouTube Music version did not accept the native playback link.");}
    }
    private void loadFeedback(){
        try{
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
            updated.put(row);feedback=updated;profile.observe(t,f);
            prefs.edit().putString("feedback",feedback.toString()).apply();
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
        loading.setOnCancelListener(d->thread.interrupt());
        loading.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{thread.interrupt();loading.dismiss();});
        thread.start();
    }
    private void message(String text){new AlertDialog.Builder(this).setMessage(text).setPositiveButton("OK",null).show();}
}
