package io.github.prohorovilja.radio.gta;

import java.util.*;

/** Public link metadata only, not a claim that all recordings are available. */
public final class StationSources {
    private StationSources(){}
    public static final String CREDIT_DATA="https://gta6radio.live/data/gta-6-radio.json";
    public static final String DATA_ATTRIBUTION="https://gta6radio.live/data";
    public static final String PLAYLIST_ATTRIBUTION="https://gist.github.com/yxssxn/0b245b4e79b9432de4af72e7abecff92";
    private static final Map<String,String> SPOTIFY;
    private static final Map<String,String> MIXES;
    static {
        Map<String,String> p=new HashMap<>();
        p.put("afrobank","7E29Ra12LHZluIs4M6r1av");
        p.put("country","1E47L4F73zJKRuoxYQpUW7");
        p.put("circoloco","7gyq2wn9TyJ7yxg8nZdWY6");
        p.put("cocoteo","6eE9hFoTclbYvPVBHbejoc");
        p.put("dirtysouth","66Z4iOuVmFQsLMFDekumMI");
        p.put("emotion","2IwrQ8J6j2qDVXfW7szNJu");
        p.put("flash","3J1n6fbbYtCROOeZmGDSJD");
        p.put("blues","3c8M2Tjt3yFoQQiS9OFluB");
        p.put("honey","4aXfh0osOiyHO9mYZDUEBQ");
        p.put("kaleidoscope","7pYJFNzZztqnBCsUtyaCoX");
        p.put("jazz","0im7tm1s9EgWRqOeQvEEBW");
        p.put("ola","3Qa2i4jpfKXFAe7IT0zWNX");
        p.put("onu","7sUkwsnvSF7nBgCvf5n2ct");
        p.put("stockyard","0ucRAshJq2766BsHYvetMx");
        p.put("symphony","2sOxEYpDn4y9auYX5qjjWA");
        p.put("chamber","7wC4IEYj0jU4gfbcAuewaN");
        p.put("sniper","6hbtP9ARMgOf7ZAxUlFV1r");
        p.put("vault","25Y5XpcVkjCd8hWAWiJpCX");
        p.put("vrock","4nE24Jc5HWZ4FRsiPt9GQe");
        p.put("vice","1jCjKe9BoBiqWSPQDzVmIS");
        p.put("vcrr","6lSAClu0E0l9xs7aa4MnOU");
        p.put("worldwide","4ApoK9x0gGBrzsRwYLdBUp");
        SPOTIFY=Collections.unmodifiableMap(p);
        Map<String,String> m=new HashMap<>();
        m.put("flash","153QBwfwKLU");
        m.put("cocoteo","0VweYz7fELs");
        m.put("stockyard","4ToXOuSdW98");
        m.put("vrock","-RwK09PE-lw");
        MIXES=Collections.unmodifiableMap(m);
    }
    public static String spotify(String id){
        String p=SPOTIFY.get(id);return p==null?null:"https://open.spotify.com/playlist/"+p;
    }
    public static String mix(String id){
        String v=MIXES.get(id);return v==null?null:"https://music.youtube.com/watch?v="+v;
    }
    public static boolean hasTracklist(StationCatalog.Station s){
        return s.kind==StationCatalog.Kind.MUSIC||s.kind==StationCatalog.Kind.HIDDEN;
    }
}
