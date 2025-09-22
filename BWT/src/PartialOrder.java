import org.jgrapht.graph.DefaultDirectedGraph;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.traverse.BreadthFirstIterator;

import java.util.ArrayList;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PartialOrder {
    boolean max = false;
    int numOfNodes;

    private DefaultDirectedGraph<Character, DefaultEdge> nodes;

    public PartialOrder() {
        numOfNodes = 0;
        this.nodes = new DefaultDirectedGraph<>(DefaultEdge.class);
    }

    public PartialOrder(boolean max){
        numOfNodes = 0;
        this.nodes = new DefaultDirectedGraph<>(DefaultEdge.class);
        this.max = max;
    }

    public ArrayList<ModifiedDuval.ModCharacter> fromString(String input) {
        Pattern vertexEdgePattern = Pattern.compile("^(?:\\(\\[(.*?)\\]), \\[(.*)\\]\\)");
        Matcher vertexEdgeMatcher = vertexEdgePattern.matcher(input);

        try {
            String edges;
            vertexEdgeMatcher.find();
            String[] vertices = vertexEdgeMatcher.group(1).split(", ");
            ArrayList<ModifiedDuval.ModCharacter> chars = new ArrayList<>();
            for (int i = 0; i < vertices.length; i++) {
                chars.add(new ModifiedDuval.ModCharacter(vertices[i].toCharArray()[0], this));
                nodes.addVertex(vertices[i].toCharArray()[0]);
            }
            edges = vertexEdgeMatcher.group(2);

            Pattern edgePattern = Pattern.compile("\\(((.*?),(.*?))\\)");
            Matcher edgeMatcher = edgePattern.matcher(edges);

            while (edgeMatcher.find()) {
                nodes.addEdge(edgeMatcher.group(2).toCharArray()[0], edgeMatcher.group(3).toCharArray()[0]);
            }

            return chars;
        } catch (IllegalStateException e) {
            System.err.println("Failed for '" + input + "'");
            throw e;
        }
    }

    //TODO: improve time complexity
    public void assignBiggerThan(Character larger, Character smaller) {
        Character _charA;
        Character _charB;

        if(max) {
            _charA = smaller;
            _charB = larger;
        } else {
            _charA = larger;
            _charB = smaller;
        }

        if(!nodes.containsVertex(_charA)) {
            nodes.addVertex(_charA);
            numOfNodes += 1;
        }

        if(!nodes.containsVertex(_charB)){
            nodes.addVertex(_charB);
            numOfNodes += 1;
        }

        nodes.addEdge(_charA, _charB);
    }

    public boolean hasCharMapped(Character character, Character smaller) {
        boolean characterToSmaller = isBiggerThan(character, smaller, true);
        if(characterToSmaller){
            return true;
        }
        boolean smallerToCharacter = isBiggerThan(smaller, character, true);
        if (smallerToCharacter){
            return true;
        }
        return false;
    }

    public boolean isBiggerThan(Character character, Character smaller, boolean onlyAssignedLetters) {
        if (character == smaller) {
            return false;
        }
        if (nodes.containsVertex(character) && nodes.containsVertex(smaller)) {
            BreadthFirstIterator<Character, DefaultEdge> breadthFirstIterator = new BreadthFirstIterator<>(nodes, character);
            while (breadthFirstIterator.hasNext()) {
                Character aChar = breadthFirstIterator.next();
                if (aChar == smaller) {
                    return true;
                }
            }
            return false;
        }else if(!onlyAssignedLetters){
            return character > smaller;
        }else {
            return false;
        }
    }

    public boolean isBiggerThan(Character character, Character smaller){
        return isBiggerThan(character, smaller, false);
    }

    @Override
    public String toString() {
        return nodes.toString();
    }

    public int getNumOfNodes() {
        return numOfNodes;
    }

    public Set<Character> getAssignedCharacters() {
        return nodes.vertexSet();
    }
}
