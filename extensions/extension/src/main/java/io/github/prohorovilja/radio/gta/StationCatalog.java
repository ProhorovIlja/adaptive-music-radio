package io.github.prohorovilja.radio.gta;

import java.util.*;
import java.util.regex.Pattern;

/** Static, local station directory. Names are factual labels, not copied audio or artwork. */
public final class StationCatalog {
    private StationCatalog() {}
    public enum Kind { MUSIC, HIDDEN, TALK, ALBUM, SCORE }
    public static final class Station {
        public final String id, name, genre, query, source;
        public final Kind kind;
        public final boolean officialPreview;
        private Station(String id,String name,String genre,Kind kind,String preview) {
            this.id=id;this.name=name;this.genre=genre;this.kind=kind;
            this.officialPreview=!preview.isEmpty();
            this.source=officialPreview?"https://www.rockstargames.com/VI/music/"+preview:
                (kind==Kind.ALBUM||kind==Kind.SCORE?"https://www.rockstargames.com/VI/music":
                    "https://www.rockstargames.com/VI/credits");
            this.query=kind==Kind.ALBUM?"Grand Theft Auto VI The Album Deluxe Atlantic Records":
                kind==Kind.SCORE?"Justice Grand Theft Auto VI Original Score":
                "GTA VI "+name+(kind==Kind.TALK?" talk radio":" radio station playlist");
        }
        public String mixQuery(){return "GTA VI "+name+" radio mix";}
    }
    private static Station s(String id,String name,String genre,Kind kind,String preview){
        return new Station(id,name,genre,kind,preview);
    }
    public static final List<Station> ALL=Collections.unmodifiableList(Arrays.asList(
        s("flash","Flash FM","Pop / dance",Kind.MUSIC,"flash-fm"),
        s("stockyard","Stockyard FM","Indie dance / electronic",Kind.MUSIC,""),
        s("circoloco","CircoLoco Records Radio","House / techno",Kind.MUSIC,""),
        s("vice","Vice City FM","1980s pop / new wave",Kind.MUSIC,""),
        s("vrock","V-Rock","Rock / hard rock",Kind.MUSIC,""),
        s("chamber","The Chamber 106.6","Metal",Kind.MUSIC,"the-chamber"),
        s("emotion","Emotion 98.3","Soft rock / ballads",Kind.MUSIC,""),
        s("honey","Honey FM","R&B / soul",Kind.MUSIC,""),
        s("dirtysouth","Dirty South Classics","Southern rap",Kind.MUSIC,"dirty-south-classics"),
        s("vcrr","VCRR (Vice City Rap Radio)","Hip-hop",Kind.MUSIC,""),
        s("cocoteo","Cocoteo FM","Latin / reggaeton",Kind.MUSIC,""),
        s("ola","Radio La Ola","Salsa / Latin",Kind.MUSIC,""),
        s("afrobank","AfroBank FM","African music / amapiano",Kind.MUSIC,"afrobank"),
        s("worldwide","Worldwide FM","Global / jazz / electronic",Kind.MUSIC,""),
        s("kaleidoscope","Kaleidoscope FM","International pop",Kind.MUSIC,""),
        s("onu","Radio On-U","Reggae / dub",Kind.MUSIC,""),
        s("country","Back Country Radio","Country",Kind.MUSIC,"back-country-radio"),
        s("blues","Gloriana Blues Radio","Blues",Kind.MUSIC,""),
        s("jazz","Leonida Jazz Radio","Jazz",Kind.MUSIC,""),
        s("symphony","Symphony FM","Classical",Kind.MUSIC,""),
        s("vault","The Vault Radio","Electronic / hidden",Kind.HIDDEN,""),
        s("sniper","The Sniper of La Perle","Haitian music / hidden",Kind.HIDDEN,""),
        s("wktt","WKTT","Talk radio",Kind.TALK,""),
        s("wipe","The Wipe","Talk radio",Kind.TALK,""),
        s("album","GTA VI: The Album","Official soundtrack",Kind.ALBUM,""),
        s("score","GTA VI: Original Score","Justice",Kind.SCORE,"")
    ));
    public static Station byId(String id){
        for(Station s:ALL)if(s.id.equals(id))return s;return null;
    }
    // Accept only playlist IDs and native YouTube video IDs, not arbitrary URLs.
    private static final Pattern PLAYLIST=Pattern.compile("(?:PL|OLAK5uy_|UU|RD|VL)[A-Za-z0-9_-]{10,100}");
    private static final Pattern VIDEO=Pattern.compile("[A-Za-z0-9_-]{11}");
    public static boolean validPlaylist(String id){
        return id!=null&&PLAYLIST.matcher(id).matches();
    }
    public static boolean validVideo(String id){return id!=null&&VIDEO.matcher(id).matches();}
}
