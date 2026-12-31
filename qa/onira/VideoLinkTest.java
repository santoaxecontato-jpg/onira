import com.aiuniverse.nexus.core.VideoLink;
import java.util.Arrays;
public class VideoLinkTest {
    static void ok(boolean c, String m) { if (!c) { System.out.println("FAIL " + m); System.exit(1); } System.out.println("PASS " + m); }
    public static void main(String[] a) {
        ok(VideoLink.video("Ferias.MP4") && VideoLink.video("a.m3u8") && VideoLink.video("a.avi") && !VideoLink.video("notas.ts") && !VideoLink.video("mp4.pdf") && !VideoLink.video(null), "quais nomes vão para o reprodutor");
        ok(VideoLink.host("https://Video.Exemplo.com.br/a.mp4?x=1").equals("video.exemplo.com.br") && VideoLink.host("https://exemplo.com:443/a.mp4").equals("exemplo.com"), "endereço https comum");
        for (String bad : new String[]{"http://exemplo.com/a.mp4", "https://u:s@exemplo.com/a.mp4", "https://exemplo.com:8443/a.mp4", "https://192.168.0.1/a.mp4", "https://127.0.0.1/a.mp4", "https://[::1]/a.mp4", "https://2130706433/a.mp4", "https://0x7f.0x1/a.mp4", "https://localhost/a.mp4", "https://roteador/a.mp4", "https://pc.local/a.mp4", "https://x.localhost/a.mp4", "file:///sdcard/a.mp4", "content://x/a.mp4", "javascript:alert(1)", "https://exemplo.com\\@mal.com/a", ""})
            ok(VideoLink.host(bad).isEmpty(), "recusa " + bad);
        ok(Arrays.equals(VideoLink.range("bytes=0-", 10), new long[]{0, 9}) && Arrays.equals(VideoLink.range("bytes=4-6", 10), new long[]{4, 6}) && Arrays.equals(VideoLink.range("bytes=4-99", 10), new long[]{4, 9}) && Arrays.equals(VideoLink.range("bytes=-3", 10), new long[]{7, 9}), "trechos pedidos ao avançar o vídeo");
        ok(VideoLink.range("bytes=10-", 10) == null && VideoLink.range("bytes=5-2", 10) == null && VideoLink.range("bytes=-", 10) == null && VideoLink.range("bytes=0-1,3-4", 10) == null && VideoLink.range("itens=1", 10) == null, "trecho impossível é recusado");
    }
}
