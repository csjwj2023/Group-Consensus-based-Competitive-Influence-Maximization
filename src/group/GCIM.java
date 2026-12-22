package group;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.*;

import influence.*;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import source.ArgsParser;
import source.Clustering;
import source.Network;
import source.SeedStorage;

public class GCIM {
	public static double start = 100;
	public static double end = 300;
	public static double inc = 100;
	public static int threads = Runtime.getRuntime().availableProcessors();
	private static Map<String, String> selectionMethods;
	private static final String[] methodNameList = new String[]{"DSSA-B", "OPIM-B+","SPBA-LR", "SPBA-UR", "SBG-UR", "SBG-LR", "GDD", "ComBIM", "WD"};
	private static final String[] methodClassList = new String[]{"DSSAForBIM", "OPIMForBIM", "SPBABCIM", "SPBABCIM", "BGCIM", "BGCIM", "HeuristicGreedy", "ComBIM", "MaxDegree"};
	private static final String[] handlers = new String[]{"select", "es","es-multi", "es-RR", "es-RR-multi", "sp-SN", "sp-Cov-RR", "sp-gr"};
	static double[] lam;
	
	public static void main(String[] args) throws IOException, ClassNotFoundException, InterruptedException
	{
		ArgsParser parser = parseArguments(args);
		String DataName = parser.getString("dataName");
		threads = parser.getInt("workers", threads);
		if (threads <= 0) {
			threads = Runtime.getRuntime().availableProcessors();
		}
		String Budgets = parser.getString("budgets", "100,300,100");

		String netFile = parser.getString("networkFile");
		String cluFile = parser.getString("clusterFile");
		Network network = Network.load(netFile);
		Clustering clustering = Clustering.load(cluFile);
		
		Vertex[] Node = new Vertex[network.nNodes];
		Vertex[] Group = new Vertex[clustering.nClusters];
		for(int i=0; i<network.nNodes; i++) {
			Node[i] = new Vertex(i);
		}
		
		for(int i=0; i<clustering.nClusters; i++) {
			Group[i] = new Vertex(i);
		}
		double[] cost = new double[network.nNodes];

		double recognition = parser.getDouble("recognition", 1.0);
		if (recognition >= 0.0 && recognition <= 1.0) {
			lam = new double[Node.length];
			for(int i = 0; i < cost.length; i++) {
				int d = network.getNEdges(i);
				cost[i] = (double)d + 1;
				lam[i] = recognition;
			}
		} else {
			lam = network.getNodeWeights();
		}

		System.out.println("DataSet: " + DataName);
		System.out.println("Node size: " + network.nNodes);
		System.out.println("Group size: " + clustering.nClusters);
		System.out.println("Edge size: " + network.getNEdges());

		String handler = parser.getString("benchmark");
		double epsilon = parser.getDouble("epsilon", 0.1);
		double delta = parser.getDouble("delta", (double)1 / network.nNodes);
		RandomWeightedSample.setInstance(network, clustering);
		double SNPercent = 0.3;
		double BudgetOnRecognition = parser.getDouble("budgetOnRecognition", 100000);
		int numOfTimes = parser.getInt("simulateTimes", 10000);

		handler(handler, Budgets, parser, network, clustering, Node, Group, cost, epsilon, delta, DataName, SNPercent, numOfTimes, BudgetOnRecognition);
	}

	private static void handler(String handler, String Budgets, ArgsParser parser, Network network, Clustering clustering,
								Vertex[] Node, Vertex[] Group, double[] cost, double epsilon, double delta, String DataName,
								double SNPercent, int numOfTimes, double BudgetOnRecognition) throws InterruptedException, IOException {
		double[] Budget;
		String[] methodList;
		switch (handler) {
			case "select" :
				Budget = getBudgets(Budgets, parser);
				methodList = getMethods(parser);
				selectSeedSet(methodList, network, clustering, Node, Group, cost, Budget, epsilon, delta, DataName, SNPercent);
				break;
			case "es" :
				methodList = getMethods(parser);
				estimateSpread(DataName, methodList, network, clustering, epsilon, Node, Group, numOfTimes);
				break;
			case "es-multi" :
				methodList = getMethods(parser);
				estimateSpreadMulti(DataName, methodList, network, clustering, epsilon, Node, Group);
				break;
			case "es-RR" :
				methodList = getMethods(parser);
				estimateSpreadRR(DataName, methodList, network, clustering, epsilon, Node, Group, true);
				break;
			case "es-RR-multi" :
				methodList = getMethods(parser);
				estimateSpreadRR(DataName, methodList, network, clustering, epsilon, Node, Group, false);
				break;
			case "sp-SN" :
				Budget = getBudgets(Budgets, parser);
				methodList = getMethods(parser);
				expWithSNSize(methodList, network, clustering, cost, Budget, epsilon, delta, Node, Group, DataName, numOfTimes, 0.2, 1.0, 0.2);
				break;
			case "sp-Cov-RR" :
				Budget = getBudgets(Budgets, parser);
				expWithLRUR(network, clustering, cost, epsilon, Budget, SNPercent, delta, Node, Group, DataName);
				break;
			case "sp-gr" :
				methodList = getMethods(parser);
				expByLam(network, clustering, epsilon, delta, SNPercent, methodList, cost, Node, Group, BudgetOnRecognition, DataName, numOfTimes);
				break;
			default:
				System.out.println("No such benchmarking, program exit.");
				System.exit(1);
		}
	}

	private static ArgsParser parseArguments(String[] args) {
		ArgsParser parser = new ArgsParser()
				.addArgument("networkFile", "n", "file name of network", true)
				.addArgument("clusterFile", "c", "file name of cluster", true)
				.addArgument("dataName", "d", "name of dataset", true)
				.addArgument("benchmark", "h", "handler name of benchmarking, the parameter range is " + Arrays.toString(handlers), true)
				.addArgument("recognition", "r", "group recognition (lambda in [0-1]), (default: 1.0), it use personalization recognition when the argument not in [0-1], such as -1", false)
				.addArgument("epsilon", "e", "maximum error (epsilon), (default: 0.1)", false)
				.addArgument("delta", "D", "maximum error deviation probability (delta), (default: 1/n)", false)
				.addArgument("budgets", "B", "budgets for benchmarking, format as minimum,maximum,increment or [budget1,budget2,budget3], default is 100,300,100, i.e. [100,200,300].", false)
				.addArgument("budgetOnRecognition", "u", "budget on recognition benchmarking, (default: 100000)", false)
				.addArgument("simulateTimes", "t", "number of simulations in influence estimation, (default: 10000)", false)
				.addArgument("workers", "p", "number of worker threads, default is All CPUs", false)
				.addArgument("baselines", "b", "list of baselines in benchmarking, use ',' to separate, default and range is " + Arrays.toString(methodNameList), false);

		parser.parse(args);
		return parser;
	}

	private static double[] getBudgets(String Budgets, ArgsParser parser) {
		double[] Budget = new double[0];
		try {
			if(Budgets.startsWith("[") && Budgets.endsWith("]")) {
				Budget = Arrays.stream(Budgets.replaceAll("[\\[\\]]", "").split(","))
						.map(String::trim)
						.filter(s -> !s.isEmpty())
						.mapToDouble(Double::parseDouble)
						.toArray();
				start = Arrays.stream(Budget).min().orElse(Double.NaN);
				end = Arrays.stream(Budget).max().orElse(Double.NaN);
			} else if (!Budgets.isEmpty() && !Budgets.startsWith("[") && !Budgets.endsWith("]")) {
				String[] b = Budgets.split(",");
				start = Integer.parseInt(b[0]);
				end = Integer.parseInt(b[1]);
				inc = Integer.parseInt(b[2]);
				int lenOfBudget = (int) ((end - start) / inc) + 1;
				Budget = new double[lenOfBudget];
				lenOfBudget = 0;
				for(double B = start; B <= end; B += inc) {
					Budget[lenOfBudget++] = B;
				}
			} else {
				throw new IllegalArgumentException("Incorrect parameter 'budgets'.");
			}
		} catch (Exception e) {
			System.out.println("Error in input parameter 'Budgets'.");
			System.out.println(parser.getUsage());
			System.exit(1);
		}
		return Budget;
	}

	private static String[] getMethods(ArgsParser parser) {
		String[] methodList = methodNameList;
		try {
			String baselines = parser.getString("baselines");
			methodList = baselines.split(",");
			if (methodList.length != 0) {
				a:
				for (String b:methodList) {
					for (String m:methodNameList) {
						if (m.equals(b)) continue a;
					}
					throw new IllegalArgumentException("Incorrect parameter 'Baselines'.");
				}
			} else {
				throw new IllegalArgumentException("Incorrect parameter 'Baselines'.");
			}
		} catch (Exception e) {
			System.out.println("Error in input parameter 'Baselines'.");
			System.out.println(parser.getUsage());
			System.exit(1);
		}
		return methodList;
	}

	private static void estimateSpreadRR(String DataName, String[] methods, Network network, Clustering clustering,
									   double epsilon, Vertex[] Node, Vertex[] Group, boolean singleSimulate) {
		StringBuilder ResultsFile = new StringBuilder(String.format("%s_simulateRR", DataName));
		if (!singleSimulate){
			ResultsFile = new StringBuilder(String.format("%s_simulateRR-Multi", DataName));
		}

		Results results = null;

		try{
			int[][][] PNodeList = new int[methods.length][][];
			int[] CNode = null;
			int index = 0;
			for(String method: methods) {
				Object[] seeds;
				seeds = SeedStorage.readArrays(String.format("Seeds_%s_%s", DataName, method));
				double[] Budget = (double[]) seeds[0];
				CNode = (int[]) seeds[1];
				int[][] PNodes = (int[][]) seeds[2];
				PNodeList[index++] = PNodes;
				if(results == null) {
					results = new Results(methods, Budget);
					ResultsFile.append(String.format("_%d_%d", (int) Budget[0], (int) Budget[Budget.length - 1]));
				}
				if(singleSimulate) {
					cul4spreadRR(network, clustering, epsilon, PNodes, CNode, Node, Group, method, results);
//					results.saveResult(ResultsFile);
				}
			}
			if(!singleSimulate) {
				cul4spreadRRMulti(network, clustering, epsilon, PNodeList, CNode, Node, Group, methods, results);
			}
            if (results != null) {
                results.saveResult(ResultsFile.toString());
            }
		} catch (Exception e) {
			System.out.println("Error to simulate spread!");
			e.printStackTrace();
		}
	}

	private static void estimateSpread(String DataName, String[] methods, Network network, Clustering clustering,
									   double epsilon, Vertex[] Node, Vertex[] Group, int numOfTimes) {
		String ResultsFile = null;
		Results results = null;

		try{
			for(String method: methods) {
				Object[] seeds;
				seeds = SeedStorage.readArrays(String.format("Seeds_%s_%s", DataName, method));
				double[] Budget = (double[]) seeds[0];
				int[] CNode = (int[]) seeds[1];
				int[][] PNodes = (int[][]) seeds[2];
				if(results == null) {
					ResultsFile = String.format("%s_simulate_%d_%d", DataName, (int) Budget[0], (int) Budget[Budget.length - 1]);
					results = new Results(methods, Budget);
				}
				if (numOfTimes <= 0) {
					cul4spreadApr(network, clustering, epsilon, PNodes, CNode, Node, Group, method, results);
				} else {
					cul4spread(network, clustering, epsilon, PNodes, CNode, Node, Group, method, numOfTimes, results);
				}
//				results.saveResult(ResultsFile);
			}
            if (results != null) {
                results.saveResult(ResultsFile);
            }
        } catch (Exception e) {
			System.out.println("Error to simulate spread!");
			e.printStackTrace();
		}
	}

	private static void estimateSpreadMulti(String DataName, String[] methods, Network network, Clustering clustering,
											double epsilon, Vertex[] Node, Vertex[] Group) {
		String ResultsFile = String.format("%s_simulateMulti_%d_%d", DataName, (int) start, (int) end);
		Results results = null;
		int[][][] PNodeList = null;
		int[] CNode = null;
		try{
			for(int i = 0; i < methods.length; i++) {
				String method = methods[i];
				Object[] seeds;
				seeds = SeedStorage.readArrays(String.format("Seeds_%s_%s", DataName, method));
				double[] Budget = (double[]) seeds[0];
				CNode = (int[]) seeds[1];
				int[][] PNodes = (int[][]) seeds[2];
				if(results == null) {
					results = new Results(methods, Budget);
				}
				if(PNodeList == null) {
					PNodeList = new int[Budget.length][][];
					for (int j = 0; j < Budget.length; j++) {
						PNodeList[j] = new int[methods.length][];
					}
				}
				for (int j = 0; j < Budget.length; j++) {
					PNodeList[j][i] = PNodes[j];
				}
			}
			cul4spreadAprMulti(network, clustering, epsilon, PNodeList, CNode, Node, Group, methods, results);
            if (results != null) {
                results.saveResult(ResultsFile);
            }
		} catch (Exception e) {
			System.out.println("Error to simulate spread!");
			e.printStackTrace();
		}
	}

	private static void selectSeedSet(String[] methods, Network network, Clustering clustering, Vertex[] Node, Vertex[] Group, double[] cost,
									  double[] Budget, double epsilon, double delta, String DataName, double SNPercent) throws InterruptedException {
		String ResultsFile = String.format("%s_%d_%d", DataName, (int) start, (int) end);
		Set<Vertex> CNode = getCNode(network, clustering, SNPercent, Node);


		network.edgeWeight = null;
		System.gc();
		Thread.sleep(1000);
		Results results = new Results(methods, Budget);

		try{
			for(String method : methods) {
				Selector selector = getSelector(method, getSelectionMethod(method), network, clustering, Node, Group, cost);
                if (selector != null) {
                    selector.setMethod(method);
                } else {
					continue;
				}
				hot(epsilon, delta, Budget[0], selector, CNode);
				selectAndSave(epsilon, delta, selector, CNode, Budget, method, DataName, results);
//				results.saveResult(ResultsFile);
			}
			results.saveResult(ResultsFile);
		} catch (Exception e) {
			System.out.println("Error to select seeds!");
			e.printStackTrace();
		}
	}

	private static void selectAndSave(double epsilon, double delta, Selector selector, Set<Vertex> CNode,
									  double[] Budget, String method, String DataName, Results results) throws InterruptedException, IOException {
		int[] CNodeList = VertexToArray(CNode);
		int[][] PNodes = new int[Budget.length][];
		for(int i=0; i < Budget.length; i++) {
			System.gc();
			Thread.sleep(1000);
			double B = Budget[i];
			int[] PNode = null;
			double time = 0.0;
			int iterations = 1;
			for (int j = 0; j < iterations; j++) {
				PNode = selector.Select(B, epsilon, delta, CNode, threads);
				time += selector.getRunTime();
			}
			PNodes[i] = PNode;
			results.add(method, i, "RunTime", time / iterations);
		}
		SeedStorage.saveArrays(Budget, CNodeList, PNodes, String.format("Seeds_%s_%s", DataName, method));
	}

	private static void cul4spreadRR(Network network, Clustering clustering, double epsilon, int[][] PNodes1, int[] CNode,
									 Vertex[] Node, Vertex[] Group, String method, Results results) throws InterruptedException {
		for(int i=1; i<3; i++) {
			int[] PNode = PNodes1[0];
			ApproSimulateReverse simulator = new ApproSimulateReverse(clustering, network, CNode, PNode, epsilon, 0.01, Node, Group, lam);
			simulator.simulationApr(threads);
		}

		System.out.println("------------------start-------------------");
		for(int i=0; i<PNodes1.length; i++) {
			System.gc();
			Thread.sleep(3000);
			int[] PNode = PNodes1[i];
			ApproSimulateReverse simulator = new ApproSimulateReverse(clustering, network, CNode, PNode, epsilon, 0.01, Node, Group, lam);
			double beginTime = System.currentTimeMillis();
			double infSpread = simulator.simulationApr(threads);
			double endTime = System.currentTimeMillis();
			results.add(method, i, "infSpread", infSpread);
			results.add(method, i, "RunTime", (endTime - beginTime));
		}
	}

	private static void cul4spreadRRMulti(Network network, Clustering clustering, double epsilon, int[][][] PNodes, int[] CNode,
									 Vertex[] Node, Vertex[] Group, String[] methods, Results results) throws InterruptedException {
		for(int i=1; i<3; i++) {
			int[] PNode = PNodes[0][0];
			ApproSimulateReverse simulator = new ApproSimulateReverse(clustering, network, CNode, PNode, epsilon, 0.01, Node, Group, lam);
			simulator.simulationApr(threads);
		}

		System.out.println("------------------start-------------------");
		for(int i=0; i<PNodes[0].length; i++) {
			System.gc();
			Thread.sleep(3000);
			ApproSimulateReverse simulator = new ApproSimulateReverse(clustering, network, CNode, PNodes[0][i], epsilon, 0.01, Node, Group, lam, PNodes[1][i]);
			double beginTime = System.currentTimeMillis();
			double[] infSpread = simulator.simulationMulti(threads);
			double endTime = System.currentTimeMillis();
			results.add(methods[0], i, "infSpread", infSpread[0]);
			results.add(methods[0], i, "RunTime", (endTime - beginTime));
			results.add(methods[1], i, "infSpread", infSpread[1]);
			results.add(methods[1], i, "RunTime", (endTime - beginTime));
		}
	}

	private static void cul4spread(Network network, Clustering clustering, double epsilon, int[][] PNodes,
								   int[] CNode, Vertex[] Node, Vertex[] Group, String method, int numOfTimes, Results results) {
		for(int i=0; i<PNodes.length; i++) {
			int[] PNode = PNodes[i];
			ApproSimulate simulator = new ApproSimulate(clustering, network, CNode, PNode, epsilon, 0.01, Node, Group, lam);
			double beginTime = System.currentTimeMillis();
			double infSpread = simulator.simulationAprFixedTimes(numOfTimes, threads);
			double endTime = System.currentTimeMillis();
			results.add(method, i, "infSpread", infSpread);
			results.add(method, i, "RunTime", endTime - beginTime);
		}
	}

	private static void cul4spreadApr(Network network, Clustering clustering, double epsilon, int[][] PNodes,
								   int[] CNode, Vertex[] Node, Vertex[] Group, String method, Results results) {
		for(int i=0; i<PNodes.length; i++) {
			int[] PNode = PNodes[i];
			ApproSimulate simulator = new ApproSimulate(clustering, network, CNode, PNode, epsilon, 0.01, Node, Group, lam);
			double beginTime = System.currentTimeMillis();
			TwoTuple<Double, Integer> infAndTimes = simulator.simulationApr(threads);
			double endTime = System.currentTimeMillis();
			double infSpread = infAndTimes.first;
			int times = infAndTimes.second;
			results.add(method, i, "infSpread", infSpread);
			results.add(method, i, "RunTime", endTime - beginTime);
			results.add(method, i, "SimTimes", times);
		}
	}

	private static void cul4spreadAprMulti(Network network, Clustering clustering, double epsilon, int[][][] PNodeList,
										   int[] CNode, Vertex[] Node, Vertex[] Group, String[] methods, Results results) throws IOException {
		for (int i = 0; i < 2; i++) {
			ApproSimulateMulit simulator0 = new ApproSimulateMulit(clustering, network, CNode, PNodeList[0], epsilon, 0.01, Node, Group, lam);
			simulator0.simulation(400, threads);
		}
		for(int i=0; i<PNodeList.length; i++) {
			int[][] PNodes = PNodeList[i];
			ApproSimulateMulit simulator = new ApproSimulateMulit(clustering, network, CNode, PNodes, epsilon, 0.01, Node, Group, lam);
			double beginTime = System.currentTimeMillis();
			double[] infSpread = simulator.simulationApr(threads);
			double endTime = System.currentTimeMillis();
			for(int j = 0; j <methods.length; j++) {
				String method = methods[j];
				results.add(method, i, "infSpread", infSpread[j]);
				results.add(method, i, "RunTime", endTime - beginTime);
			}
//			results.saveResult("temp_simulate_multi");
		}

	}

	private static void expByLam(Network network, Clustering clustering, double epsilon, double delta, double SNPercent, String[] methods,
								 double[] cost, Vertex[] Node, Vertex[] Group, double Budget, String DataName, int numOfTimes) throws IOException {

		double[] LAMs = new double[]{0.2, 0.4, 0.6, 0.8, 1.0};
		Results results = new Results(methods, LAMs, "lambdas");
		String ResultsFile = String.format("OnLambda_%s_%d", DataName, (int) Budget);

		Set<Vertex> CNode = getCNode(network, clustering, SNPercent, Node);
		System.out.println("SN Percent = " + SNPercent);
		int[] CNodeList = VertexToArray(CNode);
        for (String method : methods) {
            Selector selector = getSelector(method, getSelectionMethod(method), network, clustering, Node, Group, cost);
			if (selector == null) {
				continue;
			}
            for (int j = 0; j < LAMs.length; j++) {
                double LAM = LAMs[j];
                Arrays.fill(lam, LAM);
                int[] PNode = selector.Select(Budget, epsilon, delta, CNode, threads);
                ApproSimulate simulator = new ApproSimulate(clustering, network, CNodeList, PNode, epsilon, delta, Node, Group, lam);
                double infSpread = simulator.simulationAprFixedTimes(numOfTimes, threads);
                results.add(method, j, "spread", infSpread);
                results.add(method, j, "ABGspread", simulator.getNumActByGroup());
            }
        }
		results.saveResult(ResultsFile);
	}
	
	private static void expWithLRUR(Network network, Clustering clustering, double[] cost, double epsilon, double[] Budget,
									double SNPercent, double delta, Vertex[] Node, Vertex[] Group, String DataName) throws IOException {
		List<Selector> selectors = new ArrayList<>();
		Set<Vertex> CNode = getCNode(network, clustering, SNPercent, Node);
		selectors.add(new OPIMForIM(network, clustering, Node, Group, cost, true, lam, 1));
		selectors.add(new OPIMForIM(network, clustering, Node, Group, cost, false, lam, 1));

		String[] methods = new String[]{"LR", "UR"};
		Results results = new Results(methods, Budget);
		String ResultsFile = String.format("%s_%s", "RRCOV", DataName);

		int[] CNodeList = VertexToArray(CNode);
		for(int i = 0; i < selectors.size(); i++) {
			String method = methods[i];
			Selector selector = selectors.get(i);
			for(int j = 0; j < Budget.length; j++) {
				double budget = Budget[i];
				if(budget<=0.1) budget = 1;

				int[] PNode = selector.Select(budget, epsilon, delta, CNode, threads);
				ApproSimulate simulator = new ApproSimulate(clustering, network, CNodeList,
						PNode, epsilon, delta, Node, Group, lam);
				double infSpread = simulator.simulation(threads);
				results.add(method, j, "spread", infSpread);
				IntOpenHashSet PNodes = new IntOpenHashSet(PNode.length);
				for(int v:PNode){
					PNodes.add(v);
				}
				Sampler sampler1 = GCLTSampler.get(clustering, network, CNode, Node, Group, selector.getLR(), lam);
				double cov = DSSAForBMC.calCov(sampler1, epsilon, 0.01, Node, budget, cost, PNodes, threads);
				results.add(method, j, "RRCov", cov);
				results.add(method, j, "Rate", Math.min(cov, infSpread) / Math.max(cov, infSpread));
			}
		}
		results.saveResult(ResultsFile);
	}
	
	private static void expWithSNSize(String[] methods, Network network, Clustering clustering, double[] cost, double[] Budget, double epsilon,
									  double delta, Vertex[] Node, Vertex[] Group, String DataName, int numOfTimes, double minSNP, double maxSNP, double incSNP) throws IOException {

		SelectSN SN_distance = new SelectSN(network, clustering);
		int lenOfSNP = (int) ((maxSNP - minSNP) / incSNP + 1);
		Results[] resultList = new Results[lenOfSNP];
		String[] ResultsFileList = new String[lenOfSNP];
		for(int i = 0; i < lenOfSNP; i++) {
			resultList[i] = new Results(methods, Budget);
			ResultsFileList[i] = String.format("%s%.2f_%s", "expSN", minSNP + incSNP * i, DataName);
		}
		Results results;
		for(String method : methods) {
			Selector selector = getSelector(method, getSelectionMethod(method), network, clustering, Node, Group, cost);
			if (selector == null) {
				continue;
			}
			System.out.println("Baseline : " + method);
			lenOfSNP = 0;
			for(double SNP = minSNP; SNP <= maxSNP; SNP += incSNP) {
				results = resultList[lenOfSNP++];
				int [][] SN = SN_distance.selectByPercent(SNP, 1L);
				int [][] tmp = clustering.getNodesPCluster();
				Set<Vertex> CNode = new HashSet<>();
				for(int i = 0; i < SN.length; i++) {
					if(SN[i] != null) {
						for(int j = 0; j < SN[i].length; j++) {
							CNode.add(Node[tmp[i][j]]);
						}
					}
				}
				int[] CNodeList = VertexToArray(CNode);
				for(int i = 0; i < Budget.length; i++) {
					double B = Budget[i];
					int[] PNode = selector.Select(B, epsilon, delta, CNode, threads);
					ApproSimulate simulator = new ApproSimulate(clustering, network, CNodeList, PNode, epsilon, delta, Node, Group, lam);
					double infSpread = simulator.simulationAprFixedTimes(numOfTimes, threads);
					results.add(method, i, "avgSteps", simulator.getSpreadSteps());
					double infCLTSpread = simulator.simulationCLT(threads, numOfTimes, false);
					results.add(method, i, "avgCLTSteps", simulator.getSpreadSteps());
					results.add(method, i, "CLTSpread", infCLTSpread);
					results.add(method, i, "spread", infSpread);
				}
			}
		}
		for(int i = 0; i < lenOfSNP; i++) {
			resultList[i].saveResult(ResultsFileList[i]);
		}
	}
	
	private static void expLRUR(Network network, Clustering clustering, double[] cost, double epsilon, double[] Budget,
								  double delta, Vertex[] Node, Vertex[] Group, String DataName) throws IOException {

		double SNPercent;
		for (SNPercent = 0.5; SNPercent <= 0.5; SNPercent += 0.2){
			expWithLRUR(network, clustering, cost, epsilon, Budget, SNPercent, delta, Node, Group, DataName);
		}
	}
	
	public static Set<Vertex> getCNode(Network network, Clustering clustering, double percent, Vertex[] Node){
		SelectSN SN_distance = new SelectSN(network, clustering);
        int [][] SN = SN_distance.selectByPercent(percent, 1L);
		int [][] tmp = clustering.getNodesPCluster();
		Set<Vertex> CNode = new HashSet<>();
		for(int i = 0; i < SN.length; i++) {
			if(SN[i] != null) {
				for(int j = 0; j < SN[i].length; j++) {
					CNode.add(Node[tmp[i][j]]);
				}
			}
		}
		return CNode;
	}
	
	private static void hot(double epsilon, double Budget, double delta, Selector selector, Set<Vertex> CNode) throws InterruptedException {
		for (int i = 0; i < 2; i++) {
			selector.Select(Budget, epsilon, delta, CNode, threads);
		}

		System.gc();
		Thread.sleep(5000);
	}

	private static String getSelectionMethod(String method) {
		if (selectionMethods != null) {
			return selectionMethods.get(method);
		}
		selectionMethods = new HashMap<>();
		for (int i = 0; i < methodNameList.length; i++) {
			selectionMethods.put(methodNameList[i], methodClassList[i]);
		}

		return selectionMethods.get(method);
	}

	private static Selector getSelector(String method, String methodClass, Network network, Clustering clustering, Vertex[] Node, Vertex[] Group, double[] cost) {

		Class<?>[] paramTypes = new Class<?>[]{Network.class, Clustering.class, Vertex[].class, Vertex[].class, double[].class, String.class, double[].class};
		Object[] params = new Object[]{network, clustering, Node, Group, cost, method, lam};
		try {
			Class<?> clazz = Class.forName("group." + methodClass);
			Constructor<?> constructor = clazz.getDeclaredConstructor(paramTypes);
			return (Selector) constructor.newInstance(params);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}

	}

	private static int[] VertexToArray(Collection<Vertex> set) {
		if (set == null) return null;
		int[] list = new int[set.size()];
		int i = 0;
		for(Vertex v:set) {
			list[i++] = v.id;
		}
		return list;
	}

}
