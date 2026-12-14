package io.github.prohorovilja.radio.gta;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.app.SearchManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.text.TextWatcher;
import android.text.Editable;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Collections;

/** Private, in-app directory. No audio extraction, scheduled refresh or external account access. */
public final class GtaRadioActivity extends Activity {
    private LinearLayout rows;
    private Thread activeRequest;
    private SharedPreferences prefs;
    private String filter="";
    private String category="All";
    private static final String[] CATEGORIES={"All","Favorites","Music","Hidden","Talk","Soundtracks"};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("adaptive_gta_radio",MODE_PRIVATE);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(12),dp(16),dp(8));
        Button back=new Button(this);back.setText("Back to YouTube Music");
        back.setOnClickListener(v->finish());root.addView(back);
        TextView heading=new TextView(this);heading.setText("GTA VI Radio");heading.setTextSize(26);
        root.addView(heading);
        TextView subtitle=new TextView(this);
        subtitle.setText("Independent station directory. Search or save a verified playlist for one-tap native playback.");
        root.addView(subtitle);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Search stations or genres");
        root.addView(search);
        Spinner selector=new Spinner(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,CATEGORIES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selector.setAdapter(adapter);root.addView(selector);
        Button allSongs=new Button(this);allSongs.setText("All credited songs — search across stations");
        allSongs.setOnClickListener(v->browseAll(false));root.addView(allSongs);
        Button sources=new Button(this);sources.setText("Official sources and tracklists");
        sources.setOnClickListener(v->showSources());root.addView(sources);
        ScrollView scroll=new ScrollView(this);
        rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);
        root.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setContentView(root);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){filter=s.toString().toLowerCase(Locale.ROOT);render();}
            public void afterTextChanged(Editable e){}
        });
        selector.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){category=CATEGORIES[pos];render();}
            public void onNothingSelected(AdapterView<?> p){}
        });
        render();
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private boolean matches(StationCatalog.Station s){
        boolean kind=category.equals("All")||
            (category.equals("Favorites")&&prefs.getBoolean("favorite_"+s.id,false))||
            (category.equals("Music")&&s.kind==StationCatalog.Kind.MUSIC)||
            (category.equals("Hidden")&&s.kind==StationCatalog.Kind.HIDDEN)||
            (category.equals("Talk")&&s.kind==StationCatalog.Kind.TALK)||
            (category.equals("Soundtracks")&&(s.kind==StationCatalog.Kind.ALBUM||s.kind==StationCatalog.Kind.SCORE));
        return kind&&(s.name+" "+s.genre).toLowerCase(Locale.ROOT).contains(filter);
    }
    private void render(){
        if(rows==null)return;
        rows.removeAllViews();
        for(StationCatalog.Station s:StationCatalog.ALL){
            if(!matches(s))continue;
            Button b=new Button(this);
            b.setAllCaps(false);
            b.setText(s.name+"\n"+s.genre+(prefs.contains(s.id)?" • Saved playlist":""));
            b.setOnClickListener(v->showStation(s));rows.addView(b);
        }
        if(rows.getChildCount()==0){TextView empty=new TextView(this);empty.setText("No matching stations.");rows.addView(empty);}
    }
    private void showStation(StationCatalog.Station s){
        String saved=prefs.getString(s.id,"");
        boolean has=StationCatalog.validPlaylist(saved);
        List<String> actions=new ArrayList<>();
        if(has)actions.add("Open saved playlist");
        if(StationSources.spotify(s.id)!=null)actions.add("Open station via Morphe music links");
        if(StationSources.mix(s.id)!=null)actions.add("Open public fan mix in YouTube Music");
        if(StationSources.hasTracklist(s)){actions.add("Browse credited songs");actions.add("Play remembered song matches");actions.add("Adaptive radio from remembered station");}
        actions.addAll(Arrays.asList("Find station playlists","Find radio mixes",
            has?"Change saved playlist":"Save a YouTube Music playlist"));
        if(has)actions.add("Remove saved playlist");
        actions.add(prefs.getBoolean("favorite_"+s.id,false)?"Remove favorite station":"Favorite station");
        actions.add("Source / credits");
        String[] options=actions.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(s.name).setItems(options,(dialog,index)->{
            String choice=options[index];
            if(choice.equals("Open saved playlist"))openNative(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://music.youtube.com/playlist?list="+saved)));
            else if(choice.equals("Open station via Morphe music links"))openSpotifyStation(s);
            else if(choice.equals("Open public fan mix in YouTube Music"))
                openNative(new Intent(Intent.ACTION_VIEW,Uri.parse(StationSources.mix(s.id))));
            else if(choice.equals("Browse credited songs"))browseCredits(s);
            else if(choice.equals("Play remembered song matches"))playRemembered(s);
            else if(choice.equals("Adaptive radio from remembered station"))adaptiveStation(s);
            else if(choice.equals("Find station playlists"))searchNative(s.query);
            else if(choice.equals("Find radio mixes"))searchNative(s.mixQuery());
            else if(choice.equals("Remove saved playlist")){prefs.edit().remove(s.id).apply();render();}
            else if(choice.equals("Favorite station")||choice.equals("Remove favorite station")){
                prefs.edit().putBoolean("favorite_"+s.id,choice.equals("Favorite station")).apply();render();
            }else if(choice.equals("Source / credits"))openExternal(s.source);
            else editPlaylist(s,saved);
        }).setNegativeButton("Cancel",null).show();
    }
    private void openSpotifyStation(StationCatalog.Station s){
        new AlertDialog.Builder(this).setTitle("Import community station playlist")
            .setMessage("Uses Morphe's separate Open other music player links patch if installed. It resolves the playlist to YouTube Music songs; matches and availability may vary. Source: yxssxn's credits-based playlist.")
            .setPositiveButton("Open",(d,w)->{
                if(tryNative(new Intent(Intent.ACTION_VIEW,Uri.parse(StationSources.spotify(s.id)))))finish();
                else new AlertDialog.Builder(this).setMessage("The music-links patch is not available in this app. Search the station instead.")
                    .setPositiveButton("Search",(x,y)->searchNative(s.query)).setNegativeButton("Cancel",null).show();
            }).setNegativeButton("Cancel",null).show();
    }
    private void browseAll(boolean refresh){
        runRequest(refresh?"Refresh public credits":"Load all credited songs",()->{
            List<CreditedTracks.Song> songs=CreditedTracks.allSongs(refresh);
            return ()->showAllSongs(songs);
        },()->new AlertDialog.Builder(this).setMessage("Credits unavailable. Try again or use the station playlists.")
            .setPositiveButton("Close",null).show());
    }
    private void showAllSongs(List<CreditedTracks.Song> tracks){
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(12),0,dp(12),0);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Artist, song, station, DJ set");
        layout.addView(search);
        TextView count=new TextView(this);layout.addView(count);
        ListView list=new ListView(this);layout.addView(list,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(360)));
        List<CreditedTracks.Song> shown=new ArrayList<>();
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
        list.setAdapter(adapter);
        Runnable refresh=()->{
            shown.clear();adapter.setNotifyOnChange(false);adapter.clear();
            String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);
            for(CreditedTracks.Song track:tracks)if(track.fullLabel().toLowerCase(Locale.ROOT).contains(query)){
                shown.add(track);adapter.add(track.fullLabel());
            }
            adapter.notifyDataSetChanged();count.setText(shown.size()+" of "+tracks.size()+" credit entries");
        };
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence t,int a,int b,int c){}
            public void onTextChanged(CharSequence t,int a,int b,int c){refresh.run();}
            public void afterTextChanged(Editable e){}
        });
        refresh.run();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("GTA VI — all credited songs")
            .setView(layout).setNeutralButton("Refresh credits",(d,w)->browseAll(true))
            .setNegativeButton("Close",null).create();
        list.setOnItemClickListener((parent,view,position,id)->{
            CreditedTracks.Song track=shown.get(position);dialog.dismiss();chooseSong(track);
        });
        dialog.show();
    }
    private void browseCredits(StationCatalog.Station s){
        runRequest("Load credited songs",()->{
            List<CreditedTracks.Song> tracks=CreditedTracks.forStation(s);
            return ()->{
                if(tracks.isEmpty()){Toast.makeText(this,"No credited songs found for this station.",Toast.LENGTH_LONG).show();return;}
                showCreditedSongs(s,tracks);
            };
        },()->Toast.makeText(this,"Tracklist unavailable. Station search is still available.",Toast.LENGTH_LONG).show());
    }
    private void showCreditedSongs(StationCatalog.Station s,List<CreditedTracks.Song> tracks){
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(12),0,dp(12),0);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Filter credited songs");
        layout.addView(search);
        ListView list=new ListView(this);layout.addView(list,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(350)));
        List<CreditedTracks.Song> shown=new ArrayList<>(tracks);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>());
        list.setAdapter(adapter);
        Runnable refresh=()->{
            shown.clear();adapter.setNotifyOnChange(false);adapter.clear();
            String q=search.getText().toString().toLowerCase(Locale.ROOT);
            for(CreditedTracks.Song track:tracks)if(track.fullLabel().toLowerCase(Locale.ROOT).contains(q)){
                shown.add(track);adapter.add(track.label()+(track.guestSet.isEmpty()?"":" / "+track.guestSet));
            }
            adapter.notifyDataSetChanged();
        };
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence t,int a,int b,int c){}
            public void onTextChanged(CharSequence t,int a,int b,int c){refresh.run();}
            public void afterTextChanged(Editable e){}
        });
        refresh.run();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(s.name+" — "+tracks.size()+" credited songs")
            .setView(layout).setPositiveButton("Build native queue",(d,w)->chooseBatch(s,tracks))
            .setNegativeButton("Close",null).create();
        list.setOnItemClickListener((parent,view,position,id)->{
            CreditedTracks.Song track=shown.get(position);dialog.dismiss();chooseSong(track);
        });
        dialog.show();
    }
    private void chooseSong(CreditedTracks.Song track){
        String saved=remembered(track);
        List<String> options=new ArrayList<>();
        if(saved!=null){options.add("Open remembered native song");options.add("Forget remembered match");}
        options.addAll(Arrays.asList("Find exact native song (like and save in player)","Search YouTube Music","Open adaptive radio from this song"));
        String[] labels=options.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(track.fullLabel())
            .setItems(labels,(d,i)->{
                String choice=labels[i];
                if(choice.equals("Open remembered native song")){openNative(new Intent(Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/watch?v="+saved)));return;}
                if(choice.equals("Forget remembered match")){prefs.edit().remove(matchKey(track)).apply();chooseSong(track);return;}
                if(choice.equals("Open adaptive radio from this song")){openAdaptive(track);return;}
                if(choice.startsWith("Find exact")&&NativeSongs.available())resolveOne(track);else searchNative(track.artist+" "+track.title);
            }).setNegativeButton("Cancel",null).show();
    }
    private static String matchKey(CreditedTracks.Song song){
        // Hash exact credit strings, not untrusted input paths or fuzzy aliases.
        try{
            byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(
                (song.artist+((char)0)+song.title).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder key=new StringBuilder("match_");
            for(byte b:digest)key.append(String.format(Locale.ROOT,"%02x",b&255));
            return key.toString();
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private String remembered(CreditedTracks.Song song){
        String id=prefs.getString(matchKey(song),"");
        return StationCatalog.validVideo(id)?id:null;
    }
    private void remember(CreditedTracks.Song song,String id){
        if(!StationCatalog.validVideo(id))return;
        String key=matchKey(song);
        if(!prefs.contains(key)){
            int count=0;
            for(String name:prefs.getAll().keySet())if(name.startsWith("match_"))count++;
            if(count>=1600){
                Toast.makeText(this,"Local song match storage is full. Forget an old match first.",Toast.LENGTH_LONG).show();return;
            }
        }
        prefs.edit().putString(key,id).apply();
    }
    private void adaptiveStation(StationCatalog.Station station){
        runRequest("Read remembered station matches",()->{
            List<CreditedTracks.Song> credits=CreditedTracks.forStation(station);
            ArrayList<String> ids=new ArrayList<>(),artists=new ArrayList<>(),titles=new ArrayList<>();
            Set<String> seen=new LinkedHashSet<>();
            for(CreditedTracks.Song song:credits){
                String id=remembered(song);
                if(id!=null&&seen.add(id)&&ids.size()<100){
                    ids.add(id);artists.add(song.artist);titles.add(song.title);
                }
            }
            return ()->{
                if(ids.size()<2){
                    new AlertDialog.Builder(this).setMessage("Remember at least two station song matches first. Review a batch or choose individual recordings.")
                        .setPositiveButton("Browse station",(d,w)->showCreditedSongs(station,credits)).setNegativeButton("Cancel",null).show();return;
                }
                Intent intent=new Intent(this,AdaptiveRadioActivity.class)
                    .putExtra("station_name",station.name).putStringArrayListExtra("station_ids",ids)
                    .putStringArrayListExtra("station_artists",artists).putStringArrayListExtra("station_titles",titles)
                    .putExtra("seed_id",ids.get(0));
                try{startActivity(intent);}catch(android.content.ActivityNotFoundException e){
                    new AlertDialog.Builder(this).setMessage("Enable the separate Adaptive Music Radio patch to use this option.").setPositiveButton("Close",null).show();
                }
            };
        },()->Toast.makeText(this,"Could not load station credits.",Toast.LENGTH_LONG).show());
    }
    private void playRemembered(StationCatalog.Station station){
        runRequest("Read remembered station matches",()->{
            List<CreditedTracks.Song> credits=CreditedTracks.forStation(station);
            Set<String> ids=new LinkedHashSet<>();
            int matched=0;
            for(CreditedTracks.Song song:credits){
                String id=remembered(song);
                if(id!=null){matched++;ids.add(id);}
            }
            List<String> ordered=new ArrayList<>(ids);
            int coverage=matched;
            return ()->{
                if(ordered.isEmpty()){
                    new AlertDialog.Builder(this).setMessage("No remembered matches. Choose individual recordings or remember a reviewed batch first.")
                        .setPositiveButton("Browse station",(d,w)->showCreditedSongs(station,credits)).setNegativeButton("Close",null).show();return;
                }
                new AlertDialog.Builder(this).setTitle(station.name+" • "+coverage+"/"+credits.size()+" credits remembered")
                    .setItems(new String[]{"Credit order","Shuffle remembered recordings"},(d,i)->{
                        if(i==1)Collections.shuffle(ordered);
                        int n=(ordered.size()+24)/25;
                        String[] parts=new String[n];
                        for(int j=0;j<n;j++)parts[j]="Tracks "+(j*25+1)+"–"+Math.min(ordered.size(),(j+1)*25)+" of "+ordered.size();
                        new AlertDialog.Builder(this).setTitle("Play saved song IDs")
                            .setItems(parts,(x,j)->playSavedIds(new ArrayList<>(ordered.subList(j*25,Math.min(ordered.size(),(j+1)*25)))))
                            .setNegativeButton("Cancel",null).show();
                    }).setNegativeButton("Cancel",null).show();
            };
        },()->Toast.makeText(this,"Could not load station credits.",Toast.LENGTH_LONG).show());
    }
    private void playSavedIds(List<String> ids){
        runRequest("Prepare remembered tracks",()->{
            String url=NativeSongs.queueUrl(ids);
            return ()->new AlertDialog.Builder(this).setMessage("Open "+ids.size()+" remembered native song IDs? Availability is not guaranteed.")
                .setPositiveButton("Play",(d,w)->openNative(new Intent(Intent.ACTION_VIEW,Uri.parse(url))))
                .setNegativeButton("Cancel",null).show();
        },()->Toast.makeText(this,"Could not create native queue.",Toast.LENGTH_LONG).show());
    }
    private void openAdaptive(CreditedTracks.Song song){
        Intent intent=new Intent(this,AdaptiveRadioActivity.class)
            .putExtra("artist",song.artist).putExtra("title",song.title);
        try{startActivity(intent);}
        catch(android.content.ActivityNotFoundException e){
            new AlertDialog.Builder(this).setMessage("Select the separate Adaptive Music Radio patch to use this option.")
                .setPositiveButton("OK",null).show();
        }
    }
    private void resolveOne(CreditedTracks.Song song){
        runRequest("Find exact native song",()->{
            List<NativeSongs.Match> matches=NativeSongs.find(song.artist,song.title);
            return ()->{
                if(matches.isEmpty()){offerSearch(song);return;}
                String[] labels=new String[matches.size()];
                for(int i=0;i<labels.length;i++)labels[i]=matches.get(i).label()+" ["+matches.get(i).id+"]";
                new AlertDialog.Builder(this).setTitle("Choose metadata match (availability unverified)")
                    .setItems(labels,(d,i)->{
                        NativeSongs.Match selected=matches.get(i);
                        new AlertDialog.Builder(this).setTitle(selected.label())
                            .setMessage("Remember this metadata match locally? It does not change YouTube Music likes or certify the exact recording master.")
                            .setPositiveButton("Remember and open",(x,w)->{remember(song,selected.id);openNative(new Intent(Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/watch?v="+selected.id)));})
                            .setNeutralButton("Open only",(x,w)->openNative(new Intent(Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/watch?v="+selected.id))))
                            .setNegativeButton("Cancel",null).show();
                    })
                    .setNeutralButton("Search instead",(d,w)->searchNative(song.label()))
                    .setNegativeButton("Cancel",null).show();
            };
        },()->offerSearch(song));
    }
    private void offerSearch(CreditedTracks.Song song){
        new AlertDialog.Builder(this).setMessage("No unambiguous exact match. Search manually rather than play a different recording.")
            .setPositiveButton("Search",(d,w)->searchNative(song.label())).setNegativeButton("Cancel",null).show();
    }
    private void chooseBatch(StationCatalog.Station station,List<CreditedTracks.Song> tracks){
        if(!NativeSongs.available()){
            new AlertDialog.Builder(this).setMessage("Native resolver unavailable in this Morphe build. Use a saved playlist or the community playlist import.")
                .setPositiveButton("Station options",(d,w)->showStation(station)).setNegativeButton("Cancel",null).show();return;
        }
        List<CreditedTracks.Song> order=new ArrayList<>(tracks);
        new AlertDialog.Builder(this).setTitle("Station order")
            .setItems(new String[]{"Credit order","Shuffle credited songs"},(d,w)->{
                if(w==1)Collections.shuffle(order);
                int batches=(order.size()+24)/25;
                String[] labels=new String[batches];
                for(int i=0;i<batches;i++)labels[i]="Songs "+(i*25+1)+"–"+Math.min(order.size(),(i+1)*25)+" of "+order.size();
                new AlertDialog.Builder(this).setTitle("Choose a native playback batch")
                    .setItems(labels,(x,i)->buildBatch(station,new ArrayList<>(
                        order.subList(i*25,Math.min(order.size(),(i+1)*25)))))
                    .setNegativeButton("Cancel",null).show();
            }).setNegativeButton("Cancel",null).show();
    }
    private void buildBatch(StationCatalog.Station station,List<CreditedTracks.Song> songs){
        runRequest("Match up to "+songs.size()+" station songs",()->{
            Set<String> ids=new LinkedHashSet<>();
            List<CreditedTracks.Song> missing=new ArrayList<>();
            int duplicateCredits=0;
            java.util.Map<CreditedTracks.Song,String> resolved=new java.util.LinkedHashMap<>();
            long deadline=System.nanoTime()+90_000_000_000L;
            for(CreditedTracks.Song song:songs){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                String known=remembered(song);
                if(known!=null){resolved.put(song,known);if(!ids.add(known))duplicateCredits++;continue;}
                if(System.nanoTime()-deadline>=0){missing.add(song);continue;}
                try{
                    List<NativeSongs.Match> matches=NativeSongs.find(song.artist,song.title);
                    if(matches.size()==1){String id=matches.get(0).id;resolved.put(song,id);if(!ids.add(id))duplicateCredits++;}else missing.add(song);
                }catch(Exception|LinkageError e){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                    missing.add(song);
                }
            }
            List<String> ordered=new ArrayList<>(ids);
            if(ordered.isEmpty())return ()->new AlertDialog.Builder(this).setMessage("No unambiguous matches in this batch.")
                .setPositiveButton("Review songs",(d,w)->showCreditedSongs(station,songs)).setNegativeButton("Close",null).show();
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            String url=NativeSongs.queueUrl(ordered);
            int duplicates=duplicateCredits;
            return ()->new AlertDialog.Builder(this).setTitle(station.name)
                .setMessage(ordered.size()+" distinct song IDs matched; "+missing.size()+" unresolved or ambiguous credits; "+duplicates+" duplicate recording IDs. Playback availability is not verified. Open the native queue to like songs or use library controls.")
                .setPositiveButton("Review / play",(d,w)->reviewBatch(url,resolved))
                .setNeutralButton("Review unmatched",(d,w)->showCreditedSongs(station,missing))
                .setNegativeButton("Cancel",null).show();
        },()->new AlertDialog.Builder(this).setMessage("Native queue could not be built. No existing queue was modified.")
            .setPositiveButton("Review songs",(d,w)->showCreditedSongs(station,songs)).setNegativeButton("Close",null).show());
    }
    private void reviewBatch(String url,java.util.Map<CreditedTracks.Song,String> resolved){
        List<String> labels=new ArrayList<>();
        for(java.util.Map.Entry<CreditedTracks.Song,String> entry:resolved.entrySet())labels.add(entry.getKey().label()+" ["+entry.getValue()+"]");
        new AlertDialog.Builder(this).setTitle("Review matched recordings")
            .setItems(labels.toArray(new String[0]),(d,i)->reviewBatch(url,resolved))
            .setPositiveButton("Play",(d,w)->openNative(new Intent(Intent.ACTION_VIEW,Uri.parse(url))))
            .setNeutralButton("Remember & play",(d,w)->{
                for(java.util.Map.Entry<CreditedTracks.Song,String> entry:resolved.entrySet())remember(entry.getKey(),entry.getValue());
                openNative(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
            }).setNegativeButton("Cancel",null).show();
    }
    private interface RequestWork {Runnable run()throws Exception;}
    private void runRequest(String title,RequestWork work,Runnable failure){
        AlertDialog loading=new AlertDialog.Builder(this).setTitle(title)
            .setMessage("This request uses public music metadata or native song lookup. Cancel to leave your current playback unchanged.")
            .setNegativeButton("Cancel",null).create();
        loading.show();
        Thread worker=new Thread(()->{
            Runnable action;
            try{action=work.run();}catch(Exception|LinkageError e){action=failure;}
            Runnable result=action;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||!loading.isShowing())return;
                loading.dismiss();result.run();
            });
        },"gta-native-request");
        if(activeRequest!=null)activeRequest.interrupt();
        activeRequest=worker;
        loading.setOnCancelListener(d->worker.interrupt());
        loading.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{worker.interrupt();loading.dismiss();});
        worker.start();
    }
    private void editPlaylist(StationCatalog.Station station,String current){
        EditText input=new EditText(this);input.setSingleLine(true);
        input.setHint("YouTube Music playlist URL or ID");input.setText(current);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Save playlist — "+station.name)
            .setMessage("Use a playlist you have checked. The patch does not guarantee its tracklist or availability.")
            .setView(input).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            String text=input.getText().toString().trim();String id=text;
            if(text.contains("://")){
                try {
                    Uri uri=Uri.parse(text);String host=uri.getHost();
                    if(!"https".equals(uri.getScheme())||!("music.youtube.com".equals(host)||
                        "www.youtube.com".equals(host)||"youtube.com".equals(host))||
                        !"/playlist".equals(uri.getPath())||uri.getUserInfo()!=null||
                        (uri.getPort()!=-1&&uri.getPort()!=443)) id="";
                    else id=uri.getQueryParameter("list");
                }catch(RuntimeException e){id="";}
            }
            if(!StationCatalog.validPlaylist(id)){input.setError("Invalid YouTube playlist ID");return;}
            prefs.edit().putString(station.id,id).apply();render();d.dismiss();
        }));
        d.show();
    }
    private void searchNative(String query){
        Intent i=new Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY,query);
        if(tryNative(i)){finish();return;}
        Uri uri=Uri.parse("https://music.youtube.com/search").buildUpon().appendQueryParameter("q",query).build();
        if(tryNative(new Intent(Intent.ACTION_VIEW,uri))){finish();return;}
        new AlertDialog.Builder(this).setTitle("Search in YouTube Music")
            .setMessage("This version does not expose a compatible search intent. Copy the query and paste it into YouTube Music search.")
            .setPositiveButton("Copy",(d,w)->{
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(cm!=null){cm.setPrimaryClip(android.content.ClipData.newPlainText("Station search",query));finish();}
            }).setNegativeButton("Cancel",null).show();
    }
    private boolean tryNative(Intent i){
        try {
            i.setPackage(getPackageName());
            android.content.pm.ResolveInfo info=getPackageManager().resolveActivity(i,0);
            if(info==null||info.activityInfo==null||getClass().getName().equals(info.activityInfo.name))return false;
            startActivity(i);return true;
        }catch(RuntimeException e){return false;}
    }
    private void openNative(Intent i){
        if(tryNative(i))finish();
        else Toast.makeText(this,"This YouTube Music version cannot open the playlist internally.",Toast.LENGTH_LONG).show();
    }
    private void showSources(){
        String[] names={"Rockstar: music and radio previews","Rockstar: official credits","Spotify: official GTA destination","Justice: official score","Community: credited tracks dataset","Community: station playlists"};
        String[] urls={"https://www.rockstargames.com/VI/music","https://www.rockstargames.com/VI/credits",
            "https://newsroom.spotify.com/2026-11-20/grand-theft-auto-vi-spotify/","https://justice.lnk.to/gtaoriginalscoredigital",StationSources.DATA_ATTRIBUTION,StationSources.PLAYLIST_ATTRIBUTION};
        new AlertDialog.Builder(this).setTitle("Official sources — opens externally")
            .setItems(names,(d,i)->openExternal(urls[i])).setNegativeButton("Cancel",null).show();
    }
    @Override protected void onDestroy(){if(activeRequest!=null)activeRequest.interrupt();super.onDestroy();}
    private void openExternal(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(RuntimeException e){Toast.makeText(this,"No app available for the source link.",Toast.LENGTH_SHORT).show();}
    }
}
