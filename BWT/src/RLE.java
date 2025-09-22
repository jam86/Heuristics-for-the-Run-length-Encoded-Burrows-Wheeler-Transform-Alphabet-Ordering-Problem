import java.util.ArrayList;

public class RLE {
    public static class _encodedRLE {
        private final Byte character;
        private final int length;

        public _encodedRLE(int length, Byte character) {
            this.character = character;
            this.length = length;
        }

        public Byte getCharacter() {
            return character;
        }

        public int getLength() {
            return length;
        }
    }

    public static ArrayList<_encodedRLE> encode(Bytes text) {
        int runLength = 0;
        Byte currentChar = null;
        ArrayList<_encodedRLE> encoded = new ArrayList<>();

        for (Byte c : text) {
            if (currentChar != null && !currentChar.equals(c)) {
                encoded.add(new _encodedRLE(runLength, currentChar));
                runLength = 0;
            }

            currentChar = c;
            runLength += 1;
        }
        if (currentChar != null) {
            encoded.add(new _encodedRLE(runLength, currentChar));
        }

        return encoded;
    }
}
