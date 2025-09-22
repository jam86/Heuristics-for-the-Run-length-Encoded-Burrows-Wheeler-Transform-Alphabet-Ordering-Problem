public class WrappedString {
    private final Bytes text;
    private final int length;
    private int offset;

    public WrappedString(Bytes text) {
        this.text = text;
        this.offset = 0;
        this.length = text.length();
    }

    public void setOffset(int index) {
        this.offset = index;
    }

    public Byte charAt(int index) {
        return text.get((offset + index) % this.length());
            /*StringBuilder string0Builder = new StringBuilder();
            string0Builder.append(text.substring(offset));
            string0Builder.append(text.substring(0, this.length() - string0Builder.length()));

            return string0Builder.charAt(index);*/
    }

    public int length() {
        return this.length;
    }

    @SuppressWarnings("unused")
    public int indexOf(Byte ch) {
        return this.indexOf(ch, 0);
    }

    public int indexOf(Byte ch, int fromIndex) {
        int index = BWT.indexOf(text, ch, fromIndex);
        if (index == -1) {
            return -1;
        }

        return (offset + index) % this.length();
    }

    public Bytes getRotatedText() {
        Bytes beginning = text.slice(offset, this.length());
        if (offset > 0) {
            beginning.append(text.slice(0, offset));
        }
        return beginning;
    }

    public Bytes getOriginalText() {
        return this.text;
    }

    public int getLength() {
        return this.length;
    }
}