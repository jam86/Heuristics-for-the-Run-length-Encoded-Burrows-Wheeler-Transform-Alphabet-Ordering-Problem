import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;

public class Fitness {
    public static int fitnessRLE(BWT.Result transform) {
        return fitnessRLE((transform.getTransformedText()));
    }

    public static int fitnessRLE(String text) {
        return fitnessRLE(new Bytes(text.getBytes(StandardCharsets.UTF_8)));
    }

    public static int fitnessRLE(Bytes text) {
        int fitness = 0;
        for (RLE._encodedRLE e : RLE.encode(text)) {
            ArrayList<Byte> bytes = new ArrayList<>();
            // we store as [int][char] for the RLE where both are a byte long
            // if there are more chars in a run than in a byte, more runs are used
            int len = e.getLength();
            while(len != 0) {
                if (len > 255) {
                    len -= 255;
                    bytes.add((byte)255);
                } else {
                    bytes.add((byte)len);
                    len = 0;
                }
                bytes.add((byte) e.getCharacter());
            }
            fitness += bytes.size();
        }
        return fitness;
    }

    public static Bytes RLEtext(Bytes text) {
        Bytes bytes = new Bytes();
        for (RLE._encodedRLE e : RLE.encode(text)) {
            // we store as [int][char] for the RLE where both are a byte long
            // if there are more chars in a run than in a byte, more runs are used
            int len = e.getLength();
            while(len != 0) {
                if (len > 255) {
                    len -= 255;
                    bytes.append((byte)255);
                } else {
                    bytes.append((byte)len);
                    len = 0;
                }
                bytes.append((byte) e.getCharacter());
            }
        }
        return bytes;
    }

    public static int fitnessBzip(Bytes text, ArrayList<Byte> ordering) {
        text = new Bytes(text);
        HashMap<Byte, Byte> mapping = new HashMap<>();
        char c = 0;
        for (Byte b : ordering) {
            mapping.put(b, (byte) c);
            c++;
        }
        for (int i = 0; i < text.length(); i++) {
            Byte b = text.get(i);
            text.set(i, mapping.get(b));
        }
        /*System.err.print(text.length());
        System.err.print(" -> ");*/

        try {
            Process process = Runtime.getRuntime().exec(new String[]{"bzip2", "-c", "-z", "/dev/stdin"});
            OutputStream input = process.getOutputStream();
            input.write(text.toArray(), 0, text.length());
            input.close();
            InputStream output = process.getInputStream();
            text = new Bytes(output.readAllBytes());
            output.close();
        } catch (Exception e) {
            e.printStackTrace();
        }

        //System.err.println(text.length());
        return text.length();
    }
}
