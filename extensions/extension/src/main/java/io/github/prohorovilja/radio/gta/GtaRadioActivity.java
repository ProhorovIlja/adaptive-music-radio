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

/** Private, in-app directory. No audio extraction, scheduled refresh or external account access. */
public final class GtaRadioActivity extends Activity {
    private LinearLayout rows;
    private SharedPreferences prefs;
    private String filter="";
    private String category="All";
    private static final String[] CATEGORIES={"All","Music","Hidden","Talk","Soundtracks"};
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
        if(StationSources.hasTracklist(s))actions.add("Browse credited songs");
        actions.addAll(Arrays.asList("Find station playlists","Find radio mixes",
            has?"Change saved playlist":"Save a YouTube Music playlist"));
        if(has)actions.add("Remove saved playlist");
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
            else if(choice.equals("Find station playlists"))searchNative(s.query);
            else if(choice.equals("Find radio mixes"))searchNative(s.mixQuery());
            else if(choice.equals("Remove saved playlist")){prefs.edit().remove(s.id).apply();render();}
            else if(choice.equals("Source / credits"))openExternal(s.source);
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
    private void browseCredits(StationCatalog.Station s){
        AlertDialog loading=new AlertDialog.Builder(this).setTitle("Load credited songs")
            .setMessage("Fetching public track metadata from GTA VI Radio (gta6radio.live), based on Rockstar's credits.")
            .setNegativeButton("Cancel",null).create();
        loading.show();
        Thread request=new Thread(()->{
            try {
                List<String> tracks=CreditedTracks.forStation(s);
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()||!loading.isShowing())return;
                    loading.dismiss();
                    if(tracks.isEmpty()){Toast.makeText(this,"No credited songs found for this station.",Toast.LENGTH_LONG).show();return;}
                    String[] items=tracks.toArray(new String[0]);
                    new AlertDialog.Builder(this).setTitle(s.name+" — "+items.length+" credited songs")
                        .setItems(items,(d,i)->searchNative(items[i]))
                        .setNegativeButton("Close",null).show();
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()||!loading.isShowing())return;
                    loading.dismiss();
                    Toast.makeText(this,"Tracklist unavailable. Station search is still available.",Toast.LENGTH_LONG).show();
                });
            }
        },"gta-credit-request");
        loading.setOnCancelListener(d->request.interrupt());
        loading.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{request.interrupt();loading.dismiss();});
        request.start();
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
    private void openExternal(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(RuntimeException e){Toast.makeText(this,"No app available for the source link.",Toast.LENGTH_SHORT).show();}
    }
}
