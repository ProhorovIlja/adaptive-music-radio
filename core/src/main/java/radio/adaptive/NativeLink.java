package radio.adaptive;

import java.net.URI;
import java.net.URLDecoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parse only canonical YouTube song links; never follow redirects or accept foreign hosts. */
public final class NativeLink {
    private static final Pattern ID=Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern URL=Pattern.compile("https://[^\\s<>\\\"']{1,2048}");
    private NativeLink(){}
    public static boolean validId(String id){return id!=null&&ID.matcher(id).matches();}
    public static String videoId(String input){
        if(input==null||input.length()>8192)return null;
        String s=input.trim();
        if(validId(s))return s;
        Matcher m=URL.matcher(s);
        String result=null;
        while(m.find()){
            String id=parse(m.group().replaceFirst("[),.;!]+$",""));
            if(id==null)continue;
            if(result!=null&&!result.equals(id))return null;
            result=id;
        }
        return result;
    }
    private static String parse(String raw){
        try{
            URI u=new URI(raw);
            if(!"https".equalsIgnoreCase(u.getScheme())||u.getRawUserInfo()!=null||
                (u.getPort()!=-1&&u.getPort()!=443)||u.getHost()==null)return null;
            String h=u.getHost().toLowerCase(java.util.Locale.ROOT),p=u.getPath();
            if("youtu.be".equals(h))return p!=null&&p.length()==12&&validId(p.substring(1))?p.substring(1):null;
            if(!"music.youtube.com".equals(h)&&!"www.youtube.com".equals(h)&&!"youtube.com".equals(h)&&!"m.youtube.com".equals(h))return null;
            if(!"/watch".equals(p)||u.getRawQuery()==null)return null;
            String id=null;
            for(String pair:u.getRawQuery().split("&")){
                int i=pair.indexOf('=');
                if(i<0||!"v".equals(URLDecoder.decode(pair.substring(0,i),"UTF-8")))continue;
                String value=URLDecoder.decode(pair.substring(i+1),"UTF-8");
                if(!validId(value)||(id!=null&&!id.equals(value)))return null;
                id=value;
            }
            return id;
        }catch(Exception e){return null;}
    }
}
