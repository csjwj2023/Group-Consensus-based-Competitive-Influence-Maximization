package source;
/**
 * ModularityOptimizer
 *
 * @author Ludo Waltman
 * @author Nees Jan van Eck
 * @version 1.3.0, 08/31/15
 */


import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class ModularityOptimizer
{
	public static int max;
	public static int min;

	public static void main(String[] args) throws IOException
	{
		String outputDescription = "saved objects of network and cluster with cluster >= 3, " +
				"edges of the network, dataName_eg3.txt.";
		ArgsParser parser = new ArgsParser(outputDescription)
				.addArgument("resolution", "r", "Resolution parameter, (default: 1.0)", false)
				.addArgument("algorithm", "a", "Algorithm (1 = Louvain(default); 2 = Louvain with multilevel refinement; 3 = smart local moving)", false)
				.addArgument("dataName", "n", "Name of network", true)
				.addArgument("inputFileName", "f", "File name of network edges", true)
				.addArgument("delimiter", "d", "Delimiter of network edges, (default: \\t)", false)
				.addArgument("iterations", "i", "Number of iterations, (default: 10)", false)
				.addArgument("nRandomStarts", "m", "Number of random starts, (default: 5)", false)
				.addArgument("randomSeed", "s", "Random seed, (default: 0)", false)
				.addArgument("printOutput", "p", "Whether print output, (default: false)", false);

		parser.parse(args);
		boolean printOutput, update;
		Clustering clustering;
		double modularity, maxModularity, resolution, resolution2;
		int algorithm, i, j, modularityFunction, nIterations, nRandomStarts;
		long beginTime, endTime, randomSeed;
		Network network;
		Random random;
		String DataName="", inputFileName="", delimiter;
		VOSClusteringTechnique VOSClusteringTechnique;

		inputFileName = parser.getString("inputFileName");
		Path filePath = Paths.get(inputFileName);
		String fileDir = filePath.getParent().toString();
		DataName = parser.getString("dataName");
		resolution = parser.getDouble("resolution", 1.0);
		printOutput = parser.getBoolean("printOutput", false);
		modularityFunction = 1;
		algorithm = parser.getInt("algorithm", 1);
		nRandomStarts = parser.getInt("nRandomStarts", 5);
		nIterations = parser.getInt("iterations", 10);
		randomSeed = parser.getInt("randomSeed", 0);
		delimiter = parser.getString("delimiter", "\t");

		if (printOutput)
		{
			System.out.println("Reading input file...");
			System.out.println();
		}

		network = readInputFile(inputFileName, modularityFunction, delimiter);

		if (printOutput)
		{
			System.out.format("Number of nodes: %d%n", network.getNNodes());
			System.out.format("Number of edges: %d%n", network.getNEdges());
			System.out.println();
			System.out.println("Running " + ((algorithm == 1) ? "Louvain algorithm" : ((algorithm == 2) ? "Louvain algorithm with multilevel refinement" : "smart local moving algorithm")) + "...");
			System.out.println();
		}

		resolution2 = (resolution / (2 * network.getTotalEdgeWeight() + network.totalEdgeWeightSelfLinks));

		beginTime = System.currentTimeMillis();
		clustering = null;
		maxModularity = Double.NEGATIVE_INFINITY;
		random = new Random(randomSeed);
		for (i = 0; i < nRandomStarts; i++)
		{
			if (printOutput && (nRandomStarts > 1))
				System.out.format("Random start: %d%n", i + 1);

			VOSClusteringTechnique = new VOSClusteringTechnique(network, resolution2);

			j = 0;
			update = true;
			do
			{
				if (printOutput && (nIterations > 1))
					System.out.format("Iteration: %d%n", j + 1);

				if (algorithm == 1)
					update = VOSClusteringTechnique.runLouvainAlgorithm(random);
				else if (algorithm == 2)
					update = VOSClusteringTechnique.runLouvainAlgorithmWithMultilevelRefinement(random);
				else if (algorithm == 3)
					VOSClusteringTechnique.runSmartLocalMovingAlgorithm(random);
				j++;

				modularity = VOSClusteringTechnique.calcQualityFunction();

				if (printOutput && (nIterations > 1))
					System.out.format("Modularity: %.4f%n", modularity);
			}
			while ((j < nIterations) && update);

			if (modularity > maxModularity)
			{
				clustering = VOSClusteringTechnique.getClustering();
				maxModularity = modularity;
			}

			if (printOutput && (nRandomStarts > 1))
			{
				if (nIterations == 1)
					System.out.format("Modularity: %.4f%n", modularity);
				System.out.println();
			}
		}
		endTime = System.currentTimeMillis();

		if (printOutput)
		{
			if (nRandomStarts == 1)
			{
				if (nIterations > 1)
					System.out.println();
				System.out.format("Modularity: %.4f%n", maxModularity);
			}
			else
				System.out.format("Maximum modularity in %d random starts: %.4f%n", nRandomStarts, maxModularity);
			System.out.format("Number of communities: %d%n", clustering.getNClusters());
			System.out.format("Elapsed time: %d seconds%n", Math.round((endTime - beginTime) / 1000.0));
			System.out.println();
			System.out.println("Writing output file...");
		}
		System.out.println("Groups:" + clustering.nClusters);

		network = create_g(DataName, network, clustering, fileDir, 3);

		String outFile = DataName + "_eg3.txt";
        if (network != null) {
            writeOutputFile(Paths.get(fileDir, outFile).toString(), network);
        }

    }

	public static Network readInputFile(String fileName, int modularityFunction, String regex) throws IOException
	{
		BufferedReader bufferedReader;
		double[] edgeWeight1, edgeWeight2, nodeWeight;
		int i, j, nEdges, nLines, nNodes, comLines;
		int[] firstNeighborIndex, neighbor, nNeighbors, node1, node2;
		Network network;
		String comLine;
		String[] splittedLine;

		bufferedReader = new BufferedReader(new FileReader(fileName));

		nLines = 0;
		comLines = 0;
		do {
			comLine = bufferedReader.readLine();
			if(comLine == null) {
				break;
			}
			if(comLine.charAt(0) == '#') {//ignore comments
				comLines++;
			}
			else {
				nLines++;
			}
		}
		while (true);

		bufferedReader.close();

		bufferedReader = new BufferedReader(new FileReader(fileName));
		for(int k = 0; k < comLines; k++) {
			bufferedReader.readLine();
		}


		node1 = new int[nLines];
		node2 = new int[nLines];
		edgeWeight1 = new double[nLines];
		i = -1;
		for (j = 0; j < nLines; j++)
		{
			splittedLine = bufferedReader.readLine().split(regex);
			node1[j] = Integer.parseInt(splittedLine[0]);
			if (node1[j] > i)
				i = node1[j];
			node2[j] = Integer.parseInt(splittedLine[1]);
			if (node2[j] > i)
				i = node2[j];
			edgeWeight1[j] = (splittedLine.length > 2) ? Double.parseDouble(splittedLine[2]) : 1;
		}
		nNodes = i + 1;

		bufferedReader.close();

		nNeighbors = new int[nNodes];
		for (i = 0; i < nLines; i++)
			if (node1[i] < node2[i])
			{
				nNeighbors[node1[i]]++;
				nNeighbors[node2[i]]++;
			}

		firstNeighborIndex = new int[nNodes + 1];
		nEdges = 0;
		for (i = 0; i < nNodes; i++)
		{
			firstNeighborIndex[i] = nEdges;
			nEdges += nNeighbors[i];
		}
		firstNeighborIndex[nNodes] = nEdges;

		neighbor = new int[nEdges];
		edgeWeight2 = new double[nEdges];
		Arrays.fill(nNeighbors, 0);
		for (i = 0; i < nLines; i++)
			if (node1[i] < node2[i])
			{
				j = firstNeighborIndex[node1[i]] + nNeighbors[node1[i]];
				neighbor[j] = node2[i];
				edgeWeight2[j] = edgeWeight1[i];
				nNeighbors[node1[i]]++;
				j =  firstNeighborIndex[node2[i]] + nNeighbors[node2[i]];
				neighbor[j] = node1[i];
				edgeWeight2[j] = edgeWeight1[i];
				nNeighbors[node2[i]]++;
			}

		if (modularityFunction == 1) 
			network = new Network(nNodes, firstNeighborIndex, neighbor, edgeWeight2);
		else
		{
			nodeWeight = new double[nNodes];
			Arrays.fill(nodeWeight, 1);
			network = new Network(nNodes, nodeWeight, firstNeighborIndex, neighbor, edgeWeight2);
		}

		max=1;min=1000000;
		for(i=0;i<nNodes;i++){
			if(nNeighbors[i]>max){
				max=nNeighbors[i];
			}
			else if(nNeighbors[i]<min && nNeighbors[i]>0){
				min=nNeighbors[i];
			}
		}

		return network;
	}

	private static Network create_g(String Dataset, Network network, Clustering clustering, String fileDir, int groupSizeLim) throws IOException
	{
		int[] nnpc = clustering.getNNodesPerCluster();
		int k = 0;
		int l = 0;
		int nClusters = 0;
		int[] firstNeighborIndex, neighbor, nNeighbors;

		int[] Clusters = new int[clustering.nClusters];
		int[] Nodes = new int[network.nNodes];
		int[] cluster = new int[network.nNodes];
		Arrays.fill(Clusters, -1);
		Arrays.fill(Nodes, -1);
		Arrays.fill(cluster, -1);
		if(nnpc.length != clustering.nClusters) {
			System.out.println("error");
			return null;
		}
		int nSubNodes = 0;
		int nSubEdges = 0;
		int[][] nodepc = clustering.getNodesPerCluster();
		TreeSet<Integer> nodeset = new TreeSet<Integer>();
		for(int i=0; i<nnpc.length; i++) {
			if(nnpc[i] < groupSizeLim) {
				k++;
				continue;
			}
			Clusters[i] = nClusters;
			nClusters++;
			for(int j=0; j<nodepc[i].length; j++) {
				nodeset.add(nodepc[i][j]);
			}
		}
		int node = 0;
		for(Iterator<Integer> iter = nodeset.iterator(); iter.hasNext(); ) {
			node = iter.next();
			Nodes[node] = nSubNodes;
			cluster[node] = Clusters[clustering.getCluster(node)];
			nSubNodes++;
		}
		
		Clustering subcluster = new Clustering(nSubNodes);
		int c = 0;
		for(int i=0; i<network.nNodes; i++) {
			if(cluster[i] == -1) {
				continue;
			}
			subcluster.cluster[c] = cluster[i];
			c++;
		}
		subcluster.nClusters = nClusters;
		
		if(c != nSubNodes) {
			System.out.println("error1");
			return null;
		}
		
		firstNeighborIndex = new int[nSubNodes+1];
		int nedges = 0;
		for(int i=0; i<network.nNodes; i++) {
			if(Nodes[i] == -1)
				continue;
			
			for(int j=network.firstNeighborIndex[i]; j<network.firstNeighborIndex[i+1]; j++) {
				if(Nodes[network.neighbor[j]] == -1)
					continue;
				
				nedges++;
			}
		}
		neighbor = new int[nedges];
		nSubNodes = 0;
		nedges = 0;
		for(int i=0; i<network.nNodes; i++) {
			if(Nodes[i] == -1)
				continue;
			firstNeighborIndex[nSubNodes] = nedges;
			nSubNodes++;
			for(int j=network.firstNeighborIndex[i]; j<network.firstNeighborIndex[i+1]; j++) {
				if(Nodes[network.neighbor[j]] == -1)
					continue;
				neighbor[nedges] = Nodes[network.neighbor[j]];
				nedges++;
			}
		}
		firstNeighborIndex[nSubNodes] = nedges;
		Network subnetwork = new Network(nSubNodes, firstNeighborIndex, neighbor);
		
		subcluster.save(Paths.get(fileDir, Dataset + "Cluster-eg" + groupSizeLim).toString());
		subnetwork.save(Paths.get(fileDir, Dataset + "Network-eg" + groupSizeLim).toString());
		GDistribution(subcluster, Paths.get(fileDir, Dataset + "_groupdistribute.txt").toString());
		
		System.out.println("Nodes: " + nSubNodes);
		System.out.println("Edges: " + nedges);
		System.out.println("Num of communities: " + nnpc.length);
		System.out.println("Num of communities smaller than " + groupSizeLim + "is: " + k);
		System.out.println("Num of communities larger than or equal to " + groupSizeLim + "is: " + (nnpc.length-k-l));

		return subnetwork;
	}

	private static void writeOutputFile(String fileName, Network network) throws IOException
	{
		BufferedWriter bufferedWriter;
		String edge;
		bufferedWriter = new BufferedWriter(new FileWriter(fileName));
		for(int j=0;j<network.nNodes;j++){
			for (int k = network.firstNeighborIndex[j]; k < network.firstNeighborIndex[j+1]; k++) {
				edge = j + " " + network.neighbor[k];
				bufferedWriter.write(edge);
				bufferedWriter.newLine();
			}
		}

		bufferedWriter.close();
	}

	public static void GDistribution(Clustering clustering, String outputFileName) throws IOException{
		int n = 0;
		int[] nnpc = clustering.getNNodesPerCluster();
		int[] num_group;
		int maxgroup=1, mingroup=1000000;
		for(int i=0; i<nnpc.length; i++){
			n = nnpc[i];
			if(n>maxgroup){
				maxgroup=n;
			}
			if(n<mingroup && n>0){
				mingroup=n;
			}
		}
		System.out.println("maxgroup: "+maxgroup+"\nmingroup: "+mingroup);
		num_group = new int[maxgroup+1];
		Arrays.fill(num_group, 0);
		for(int i=0; i<nnpc.length; i++){
			num_group[nnpc[i]]++;
		}
		
		int[] num_group_eg = new int[maxgroup+1];
		for(int i=1; i<maxgroup+1; i++){
			num_group_eg[i] = num_group[i] + num_group_eg[i-1];
		}
		BufferedWriter bufferedWriter;
		int i, nNodes;

		nNodes = clustering.getNNodes();

		bufferedWriter = new BufferedWriter(new FileWriter(outputFileName));

		for(i=0; i<maxgroup+1; i++) {
			bufferedWriter.write(" "+num_group[i]);
			bufferedWriter.newLine();
		}
		bufferedWriter.newLine();bufferedWriter.newLine();
		for(i=0; i<maxgroup+1; i++) {
			bufferedWriter.write(" "+num_group_eg[i]);
			bufferedWriter.newLine();
		}

		bufferedWriter.close();
	}
}

