import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Can this PC be reached from outside, before any Minecraft server stands there?
 *
 * <p>Run it with the very Java the server will use, so that the one firewall rule is tested too:
 * {@code java ReachCheck.java 25565}. It prints an address to open in a phone's browser, with the
 * phone on mobile data. The page says whether TCP came through, asks the phone to send one UDP
 * packet to the same port (a browser can only do that as a STUN question, which this answers), and
 * measures forty round trips. The game needs TCP; Sable sends the ships over UDP on the same port.
 *
 * <p>It hands out one fixed page and reads no file, so nothing on the PC can be fetched with it. It
 * stops by itself after fifteen minutes. With {@code local} as the second word it listens to this PC
 * only, for trying the page itself.
 */
public class ReachCheck {
    private static final int MINUTES = 15;
    private static final int STUN_COOKIE = 0x2112A442;
    private static final AtomicInteger UDP_SEEN = new AtomicInteger();

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 25565;
        boolean localOnly = args.length > 1 && args[1].equals("local");
        InetSocketAddress where = localOnly
                ? new InetSocketAddress(InetAddress.getLoopbackAddress(), port)
                : new InetSocketAddress(port);

        HttpServer http = HttpServer.create(where, 0);
        http.setExecutor(Executors.newFixedThreadPool(4));
        http.createContext("/", ReachCheck::page);
        http.createContext("/ping", x -> send(x, "text/plain", "ok"));
        http.createContext("/udp", x -> send(x, "text/plain", String.valueOf(UDP_SEEN.get())));
        http.start();

        Thread udp = new Thread(() -> listenUdp(where), "udp");
        udp.setDaemon(true);
        udp.start();

        if (localOnly) {
            System.out.println("Only for this PC: http://127.0.0.1:" + port + "/");
        } else {
            printAddresses(port);
        }
        System.out.println("It stops by itself in " + MINUTES + " minutes, or with Ctrl+C.");
        Thread.sleep(MINUTES * 60_000L);
        System.exit(0);
    }

    private static void printAddresses(int port) throws IOException {
        System.out.println("Open one of these in the phone's browser, Wi-Fi off:");
        for (NetworkInterface card : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!card.isUp() || card.isLoopback()) continue;
            for (InetAddress a : Collections.list(card.getInetAddresses())) {
                // 2000::/3, the addresses that lead somewhere from outside
                if (a instanceof Inet6Address && (a.getAddress()[0] & 0xE0) == 0x20) {
                    System.out.println("  http://[" + a.getHostAddress().replaceAll("%.*", "") + "]:" + port + "/");
                }
            }
        }
    }

    private static void page(HttpExchange x) throws IOException {
        boolean six = x.getRemoteAddress().getAddress() instanceof Inet6Address;
        log("TCP came through, over " + (six ? "IPv6" : "IPv4"));
        send(x, "text/html; charset=utf-8", PAGE.replace("%KIND%", six ? "IPv6" : "IPv4"));
    }

    private static void send(HttpExchange x, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", type);
        x.getResponseHeaders().set("Cache-Control", "no-store");
        x.sendResponseHeaders(200, bytes.length);
        try (var out = x.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void listenUdp(InetSocketAddress where) {
        try (DatagramSocket socket = new DatagramSocket(where)) {
            byte[] room = new byte[1500];
            while (true) {
                DatagramPacket in = new DatagramPacket(room, room.length);
                socket.receive(in);
                if (UDP_SEEN.incrementAndGet() == 1) log("UDP came through");
                byte[] answer = stunAnswer(in);
                if (answer != null) socket.send(new DatagramPacket(answer, answer.length, in.getSocketAddress()));
            }
        } catch (IOException e) {
            log("UDP could not listen: " + e.getMessage());
        }
    }

    /** The smallest true answer to a STUN Binding request (RFC 8489): where the question came from. */
    private static byte[] stunAnswer(DatagramPacket in) {
        ByteBuffer q = ByteBuffer.wrap(in.getData(), 0, in.getLength());
        if (in.getLength() < 20 || q.getShort() != 0x0001) return null;
        q.getShort();
        if (q.getInt() != STUN_COOKIE) return null;
        byte[] id = new byte[12];
        q.get(id);

        byte[] address = in.getAddress().getAddress();
        byte[] mask = ByteBuffer.allocate(16).putInt(STUN_COOKIE).put(id).array();
        ByteBuffer a = ByteBuffer.allocate(20 + 8 + address.length);
        a.putShort((short) 0x0101).putShort((short) (8 + address.length)).putInt(STUN_COOKIE).put(id);
        a.putShort((short) 0x0020).putShort((short) (4 + address.length));
        a.put((byte) 0).put((byte) (address.length == 16 ? 2 : 1));
        a.putShort((short) (in.getPort() ^ (STUN_COOKIE >>> 16)));
        for (int i = 0; i < address.length; i++) a.put((byte) (address[i] ^ mask[i]));
        return a.array();
    }

    private static void log(String line) {
        System.out.println(LocalTime.now().truncatedTo(ChronoUnit.SECONDS) + "  " + line);
    }

    private static final String PAGE = """
        <!DOCTYPE html><meta charset="utf-8"><meta name="viewport" content="width=device-width">
        <title>Reach check</title>
        <style>body{font:18px/1.5 system-ui;margin:2rem;max-width:32rem;background:#14161b;color:#e8e6df}
        b{color:#8fd3a6}.no{color:#e59a86}</style>
        <h1>The PC is reached</h1>
        <p><b>Game traffic (TCP): yes</b>, over %KIND%.</p>
        <p id="u">Ship traffic (UDP): asking&hellip;</p>
        <p id="r">Round trips: measuring&hellip;</p>
        <script>
        const say=(id,t,no)=>{const e=document.getElementById(id);e.textContent=t;if(no)e.className='no'};
        const count=async()=>+(await(await fetch('/udp')).text());
        (async()=>{
          const before=await count();
          try{
            const p=new RTCPeerConnection({iceServers:[{urls:'stun:'+location.host}]});
            p.createDataChannel('x');await p.setLocalDescription(await p.createOffer());
          }catch(e){say('u','Ship traffic (UDP): this browser cannot ask ('+e.message+')',true)}
          let ok=false;
          for(let i=0;i<12&&!ok;i++){await new Promise(r=>setTimeout(r,500));ok=await count()>before}
          say('u',ok?'Ship traffic (UDP): yes':'Ship traffic (UDP): nothing arrived',!ok);
          const t=[];
          for(let i=0;i<40;i++){const s=performance.now();await fetch('/ping');t.push(performance.now()-s);
            await new Promise(r=>setTimeout(r,100))}
          t.sort((a,b)=>a-b);
          say('r','Round trips: middle '+t[20].toFixed(0)+' ms, slow ones '+t[37].toFixed(0)+' ms, worst '+t[39].toFixed(0)+' ms');
        })();
        </script>
        """;
}
