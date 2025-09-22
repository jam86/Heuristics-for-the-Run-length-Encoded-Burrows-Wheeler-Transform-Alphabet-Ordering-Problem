import java.util.ArrayList;

public interface Crossover<T> {
    public ArrayList<ArrayList<T>> crossover(ArrayList<T> a, ArrayList<T> b);
    public ArrayList<ArrayList<T>> crossover(ArrayList<T> a, ArrayList<T> b, StringBuilder log);
}
