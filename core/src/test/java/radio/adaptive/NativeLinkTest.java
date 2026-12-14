package radio.adaptive;

public final class NativeLinkTest {
    private static int n;
    private static void test(String input,String expected){
        String actual=NativeLink.videoId(input);
        if(!java.util.Objects.equals(actual,expected))throw new AssertionError(input+" -> "+actual);
        n++;
    }
    public static void main(String[] args){
        String id="abcdefghijk";
        test(id,id);
        test("https://music.youtube.com/watch?v="+id+"&si=token",id);
        test("Listen here: https://youtu.be/"+id+"?si=token",id);
        test("https://www.youtube.com/watch?list=RDabc&v="+id,id);
        test("https://youtu.be/"+id+".",id);
        test("https://m.youtube.com/watch?v="+id,id);
        test("https://music.youtube.com.evil.example/watch?v="+id,null);
        test("https://music.youtube.com@evil.example/watch?v="+id,null);
        test("https://evil.example@music.youtube.com/watch?v="+id,null);
        test("https://music.youtube.com:444/watch?v="+id,null);
        test("http://music.youtube.com/watch?v="+id,null);
        test("https://music.youtube.com/playlist?list="+id,null);
        test("https://music.youtube.com/watch?v="+id+"&v=abcdefghij2",null);
        test("https://youtu.be/"+id+" https://youtu.be/abcdefghij2",null);
        test("https://youtu.be/"+id+"/extra",null);
        test("https://youtu.be/"+id+"%2F",null);
        test("",null);
        test(null,null);
        System.out.println("PASS "+n+" native link assertions");
    }
}
