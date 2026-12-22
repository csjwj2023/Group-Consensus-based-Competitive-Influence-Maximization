package influence;

public class Vertex {
	public int id;
	
	public Vertex(int number){
		id = number;
	}
	
	@Override
	public int hashCode() {
		return id;
	}
	
	public boolean equals(Vertex v) {
		return this == v;
	}
}
