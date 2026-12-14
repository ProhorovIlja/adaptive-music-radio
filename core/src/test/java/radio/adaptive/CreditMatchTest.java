package radio.adaptive;

public final class CreditMatchTest {
    private static int n;
    private static void check(boolean b){if(!b)throw new AssertionError("case "+(n+1));n++;}
    public static void main(String[] args){
        check(CreditMatch.artist("A feat. B","A, B"));
        check(CreditMatch.artist("A ft. B & C","A, B, C"));
        check(CreditMatch.artist("A featuring B","A and B"));
        check(!CreditMatch.artist("A feat. B","A"));
        check(!CreditMatch.artist("A, B","B, A"));
        check(!CreditMatch.artist("A, B","A, C"));
        check(!CreditMatch.artist("AB","A, B"));
        check(CreditMatch.title("Don’t Stop","Don't Stop"));
        check(!CreditMatch.title("Song (Remix)","Song"));
        check(!CreditMatch.title("Song (Live)","Song (Studio)"));
        check(!CreditMatch.title("Song (Clean)","Song (Explicit)"));
        check(!CreditMatch.title("",""));
        System.out.println("PASS "+n+" credit match assertions");
    }
}
