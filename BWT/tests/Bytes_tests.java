import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;

public class Bytes_tests {

    @Test
    public void testReversing() {
        Bytes bytes = new Bytes(7);
        bytes.append(new Bytes("1234567".getBytes(StandardCharsets.UTF_8)));
        Bytes inverseBytes = new Bytes(7);
        inverseBytes.append(new Bytes("7654321".getBytes(StandardCharsets.UTF_8)));

        bytes.reverse();
        assertEquals(bytes, inverseBytes);
    }

    @Test
    public void testReversingEven() {
        Bytes bytes = new Bytes(8);
        bytes.append(new Bytes("12345678".getBytes(StandardCharsets.UTF_8)));
        Bytes inverseBytes = new Bytes(8);
        inverseBytes.append(new Bytes("87654321".getBytes(StandardCharsets.UTF_8)));

        bytes.reverse();
        assertEquals(bytes, inverseBytes);
    }

}
