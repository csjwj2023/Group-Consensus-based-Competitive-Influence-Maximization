package group;

import java.util.Set;

import influence.Vertex;

public abstract class Selector {

	public double runTime;
	public String method;

	public abstract int[] Select(double buget, double epsilon, double delta, Set<Vertex> CNode, int threadNum);


	public String getMethod() {
		return method;
	}

	public void setMethod(String method) {
		this.method = method;
	}

	public boolean getLR() {
		return false;
	};

	public double getRunTime() {
		return runTime;
	}

	public void setRunTime(double runTime) {
		this.runTime = runTime;
	}

	public void setLam(double[] lam) {

	}
}
