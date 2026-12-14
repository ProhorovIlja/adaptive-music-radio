package radio.adaptive;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

/** Conservative credit matching. Alternate artist joiners are formatting, not missing artists. */
public final class CreditMatch {
    private CreditMatch(){}
    public static String text(String s){
        return Normalizer.normalize(Objects.requireNonNull(s),Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]+"," ").trim();
    }
    public static boolean title(String expected,String actual){
        String a=text(expected),b=text(actual);
        return !a.isEmpty()&&a.equals(b);
    }
    private static String artistJoiners(String s){
        // A collaboration must still contain every credited artist, in the same order.
        // Do not discard guest names or use substring/fuzzy matching.
        return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replaceAll("\\s+(?:featuring|feat\\.?|ft\\.?|and|&)\\s+"," , ")
            .replaceAll("\\s*[,]\\s*"," , ")
            .replaceAll("\\s+"," ").trim();
    }
    public static boolean artist(String expected,String actual){
        if(title(expected,actual))return true;
        String a=artistJoiners(expected),b=artistJoiners(actual);
        if(!a.contains(" , ")||!b.contains(" , "))return false;
        String[] x=a.split(" , ",-1),y=b.split(" , ",-1);
        if(x.length!=y.length||x.length<2)return false;
        for(int i=0;i<x.length;i++)if(!title(x[i],y[i]))return false;
        return true;
    }
}
