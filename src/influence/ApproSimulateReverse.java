package influence;

import group.RandomWeightedSample;
import it.unimi.dsi.fastutil.ints.*;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import source.Clustering;
import source.Network;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class ApproSimulateReverse {
	int [] groupOfNode;
	int [] firstNeighborIndex;
	int [] neighbor;
	static final int PACTIVE = 1;
	static final int NACTIVE = -1;
	static final int INACTIVE = 0;
	static final int MAX_STEP = Integer.MAX_VALUE;

	static Random r = new Random();
	IntOpenHashSet CNode; // competitors
	IntOpenHashSet PNode; // seed set
	IntOpenHashSet PNode2; // seed set
	int nodeSize;
	int groupSize;
	double[] lam;
	double Delta;
	static final double e = Math.E;

	RandomWeightedSample rws;
	double spreadSum = 0.0;
	double epsilon;


	public ApproSimulateReverse(Clustering clustering, Network network, int[] CNode, int[] PNode, double epsilon,
								double delta, Vertex [] Node, Vertex [] Group, double[] lam, int[] PNode2){
		this.firstNeighborIndex = network.firstNeighborIndex;
		this.neighbor = network.neighbor;
		this.groupOfNode = clustering.getClusters();
		this.CNode = new IntOpenHashSet(CNode);
		this.PNode = new IntOpenHashSet(PNode.length);
		for (int i:PNode) {
			if (this.CNode.contains(i)) continue;
			this.PNode.add(i);
		}
		if(PNode2 != null) {
			this.PNode2 = new IntOpenHashSet(PNode2.length);
			for (int i:PNode2) {
				if (this.CNode.contains(i)) continue;
				this.PNode2.add(i);
			}
		}
		this.rws = RandomWeightedSample.getInstance();
		nodeSize = Node.length;
		groupSize = Group.length;

		this.Delta = delta;
		this.epsilon = epsilon;
		if(lam == null) {
			lam = new double[Node.length];
			Arrays.fill(lam, 1.0);
		}
		this.lam = lam;
	}

	public ApproSimulateReverse(Clustering clustering, Network network, int[] CNode, int[] PNode, double epsilon,
								double delta, Vertex [] Node, Vertex [] Group, double[] lam){
		this(clustering, network, CNode, PNode, epsilon, delta, Node, Group, lam, null);
	}

	public double[] simulationMulti(int threadNum) {
		double[] spreadSum = new double[2];
		final double ST = (double) 1 + 4 * (1 + epsilon) * (e - 2) * Math.log(2 / Delta) / epsilon / epsilon;
		AtomicInteger ite1 = new AtomicInteger(0);
		AtomicInteger ite2 = new AtomicInteger(0);
		final CountDownLatch latch0 = getCountDownLatchWithStopTMulti(threadNum, ST, ite1, ite2, spreadSum);
		try {
			latch0.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		int N1 = ite1.getAndIncrement();
		int N2 = ite2.getAndIncrement();

		spreadSum[0] = nodeSize * spreadSum[0] / N1;
		spreadSum[1] = nodeSize * spreadSum[1] / N2;
		return spreadSum;
	}

	public double simulationApr(int threadNum) {
		spreadSum = 0.0;
		final double ST = (double) 1 + 4 * (1 + epsilon) * (e - 2) * Math.log(2 / Delta) / epsilon / epsilon;
		AtomicInteger ite = new AtomicInteger(0);
		final CountDownLatch latch0 = getCountDownLatchWithStopT(threadNum, ST, ite);
		try {
			latch0.await();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		int NN = ite.getAndIncrement();

		spreadSum = nodeSize * spreadSum / NN;
		return spreadSum;
	}

	private CountDownLatch getCountDownLatchWithStopT(int threadNum, double stopT, AtomicInteger ite) {
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			Thread thread = new Thread(()->{
				Int2IntOpenHashMap approveMap = new Int2IntOpenHashMap();
				Int2IntOpenHashMap PReverse = new Int2IntOpenHashMap();
				Int2IntOpenHashMap NReverse = new Int2IntOpenHashMap();
				approveMap.defaultReturnValue(-1);
				PReverse.defaultReturnValue(-1);
				NReverse.defaultReturnValue(-1);

                do {
					PReverse.clear();
					NReverse.clear();
					approveMap.clear();
					int root = r.nextInt(nodeSize);
                    int count = Simulate(root, approveMap, PReverse, NReverse, PNode);
					synchronized (this) {
						spreadSum += count;
					}
					ite.incrementAndGet();
                } while (!(spreadSum >= stopT));
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	private CountDownLatch getCountDownLatchWithStopTMulti(int threadNum, double stopT, AtomicInteger ite1, AtomicInteger ite2, double[] spreadSum) {
		final CountDownLatch latch = new CountDownLatch(threadNum);
		for(int i = 1; i <= threadNum; i++) {
			Thread thread = new Thread(()->{
				Int2IntOpenHashMap approveMap = new Int2IntOpenHashMap();
				Int2IntOpenHashMap PReverse = new Int2IntOpenHashMap();
				Int2IntOpenHashMap NReverse = new Int2IntOpenHashMap();
				approveMap.defaultReturnValue(-1);
				PReverse.defaultReturnValue(-1);
				NReverse.defaultReturnValue(-1);
				do {
					PReverse.clear();
					NReverse.clear();
					approveMap.clear();
					int root = r.nextInt(nodeSize);
					if (spreadSum[0] < stopT){
						int count1 = Simulate(root, approveMap, PReverse, NReverse, PNode);
						synchronized (spreadSum) {
							spreadSum[0] += count1;
						}
						ite1.incrementAndGet();
					}
					if (spreadSum[1] < stopT){
						int count2 = Simulate(root, approveMap, PReverse, NReverse, PNode2);
						synchronized (spreadSum) {
							spreadSum[1] += count2;
						}
						ite2.incrementAndGet();
					}
				} while (spreadSum[0] < stopT || spreadSum[1] < stopT);
				latch.countDown();
			}, "Thread-S"+i);
			thread.start();
		}
		return latch;
	}

	public boolean isGroup(int x) {
		if (x >= nodeSize + groupSize) {
			throw new IllegalArgumentException("Error: node index out of range.");
		}
        return x >= nodeSize;
	}

	public int getNEdges(int node) {
		return firstNeighborIndex[node + 1] - firstNeighborIndex[node];
	}

	public int getNeighbor(int i, int j) {
		return neighbor[firstNeighborIndex[i] + j];
	}


	private int Simulate(int root, Int2IntOpenHashMap approveMap, Int2IntOpenHashMap PReverse, Int2IntOpenHashMap NReverse, IntOpenHashSet PNode) {

		Int2ObjectOpenHashMap<NodeInfo> Rev2NextMap = new Int2ObjectOpenHashMap<>();

		int rootGroup = getGroupOfNode(root, approveMap);
		int stateRG = INACTIVE;
		IntOpenHashSet q = new IntOpenHashSet();
		IntOpenHashSet tmpQ = new IntOpenHashSet();
		Object2IntOpenHashMap<NodeInfo> toSpread = new Object2IntOpenHashMap<>();
		Object2IntOpenHashMap<NodeInfo> toSpreadG = new Object2IntOpenHashMap<>();
		Object2IntOpenHashMap<NodeInfo> tmpToSpread = new Object2IntOpenHashMap<>();
		Object2IntOpenHashMap<NodeInfo> tmpToSpreadG = new Object2IntOpenHashMap<>();
		toSpread.defaultReturnValue(-1);
		toSpreadG.defaultReturnValue(-1);
		tmpToSpread.defaultReturnValue(-1);
		tmpToSpreadG.defaultReturnValue(-1);

		boolean reachable = isReachable(root, approveMap, PReverse, NReverse, PNode, rootGroup);

		int k, pv, nv;
		if (!reachable) {
			return 0;
		}
		if(rootGroup != -1) {
			q.add(rootGroup);
			Rev2NextMap.put(rootGroup, new NodeInfo(rootGroup));
		}
		int ite = 0;
		int maxIte = nodeSize;
		NodeInfo nodeInfo;
		groupWhile:
		while (!q.isEmpty() && ite <= maxIte) {
			for (int u:q) {
				if (isGroup(u)) {
					if((nv = NReverse.get(u)) == -1) {
						nv = rws.randomNode(u - nodeSize);
						NReverse.put(u, nv);
					}
					if((pv = PReverse.get(u)) == -1) {
						pv = rws.randomNode(u - nodeSize);
						PReverse.put(u, pv);
					}
					reverse(u, nv ,pv, Rev2NextMap, tmpQ, toSpreadG, toSpread, approveMap);
				} else {
					if (CNode.contains(u)) {
						nodeInfo = Rev2NextMap.get(u);
						nodeInfo.activeTimeN = 0;
						toSpread.put(nodeInfo, 0);
					}
					else if (PNode.contains(u)) {
						nodeInfo = Rev2NextMap.get(u);
						nodeInfo.activeTimeP = 0;
						toSpread.put(nodeInfo, 0);
					} else {
						if((nv = NReverse.get(u)) == -1) {
							int nEdges = getNEdges(u);
							k = r.nextInt(nEdges);
							nv = getNeighbor(u, k);
							NReverse.put(u, nv);
						}
						if((pv = PReverse.get(u)) == -1) {
							int nEdges = getNEdges(u);
							k = r.nextInt(nEdges);
							pv = getNeighbor(u, k);
							PReverse.put(u, pv);
						}
						reverse(u, nv, pv, Rev2NextMap, tmpQ, toSpread, toSpread, approveMap);
					}
				}
			}

			int minStep = 0;
			int step = minStep;
			while (!toSpread.isEmpty() || !toSpreadG.isEmpty()) {
				step = minStep;
				minStep = nodeSize;
				NodeInfo nextNode;
				for (Object2IntMap.Entry<NodeInfo> e: toSpreadG.object2IntEntrySet()) {
					int i = e.getIntValue();
					NodeInfo u = e.getKey();
					int stateG = INACTIVE;
					if (i > step) {
						if(i < minStep) minStep = i;
						tmpToSpreadG.put(u, i);
						continue;
					}
					if(u.activeTimeP > u.activeTimeN) {
						stateG = NACTIVE;
					} else if (u.activeTimeN > u.activeTimeP) {
						stateG = PACTIVE;
					} else if (u.activeTimeP != MAX_STEP) {
						if (u.activeOne == -1) {
							u.activeOne = r.nextInt(2);
						}
						stateG = u.activeOne == 0 ? NACTIVE : PACTIVE;
					} else {
						throw new IllegalArgumentException("Unknown error.");
					}
					if(u.id == rootGroup) {
						stateRG = stateG;
						break groupWhile;
					}

					IntArrayList Next = u.NextN;
					if(stateG == PACTIVE) {
						for (int w:Next) {
							nextNode = Rev2NextMap.get(w);
							nextNode.activeTimeG = step;
							if (nextNode.activeTimeP > step) {
								nextNode.activeTimeP = step;
								toSpread.put(nextNode, step);
							}
						}
					} else {
						for (int w:Next) {
							nextNode = Rev2NextMap.get(w);
							nextNode.activeTimeG = -step;
							if(nextNode.activeTimeN > step) {
								nextNode.activeTimeN = step;
								toSpread.put(nextNode, step);
							}
						}
					}

					if(!isGroup(u.id)) {
						throw new IllegalArgumentException("error: should be a group.");
					}
				}

				for (Object2IntMap.Entry<NodeInfo> e: toSpread.object2IntEntrySet()) {
					int i = e.getIntValue();
					NodeInfo u = e.getKey();
					if (i > step) {
						if(i < minStep) minStep = i;
						tmpToSpread.put(u, i);
					}
				}

				for (Object2IntMap.Entry<NodeInfo> e: toSpread.object2IntEntrySet()) {
					int i = e.getIntValue();
					NodeInfo u = e.getKey();
					int state = INACTIVE;
					if (i > step) {
						continue;
					}

					if (u.activeTimeP == u.activeTimeN) {
						if(u.activeTimeP != step) {
							if (u.activeTimeG == -step) {
								state = NACTIVE;
							} else if (u.activeTimeG == step) {
								state = PACTIVE;
							} else {
								throw new IllegalArgumentException("Unknown error.");
							}
						} else if (u.activeOne == -1) {
							if(u.activeTimeG == u.activeTimeP) u.activeOne = 1;
							else if(u.activeTimeG == -u.activeTimeN) u.activeOne = 0;
							else u.activeOne = r.nextInt(2);
							state = u.activeOne == 0 ? NACTIVE : PACTIVE;
						} else {
							state = u.activeOne == 0 ? NACTIVE : PACTIVE;
						}
					} else if(u.activeTimeP < u.activeTimeN) {
						if(u.activeTimeP == step) {
							state = PACTIVE;
						} else if (u.activeTimeG == -step) {
							state = NACTIVE;
						}
					} else if (u.activeTimeN < u.activeTimeP) {
						if(u.activeTimeN == step) {
							state = NACTIVE;
						} else if (u.activeTimeG == step) {
							state = PACTIVE;
						}
					} else{
						continue ;
					}

					if(state == PACTIVE) {
						IntArrayList Next = u.NextP;
						for (int w:Next) {
							nextNode = Rev2NextMap.get(w);
							if(nextNode.activeTimeP > step + 1) {
								nextNode.activeTimeP = step + 1;
								minStep = step + 1;
								if(nextNode.activeTimeN <= step) continue;
								if(isGroup(w)) tmpToSpreadG.put(nextNode, step + 1);
								else tmpToSpread.put(nextNode, step + 1);
							}
						}
					} else {
						IntArrayList Next = u.NextN;
						for (int w:Next) {
							nextNode = Rev2NextMap.get(w);
							if(nextNode.activeTimeN > step + 1) {
								nextNode.activeTimeN = step + 1;
								minStep = step + 1;
								if(nextNode.activeTimeP <= step) continue;
								if(isGroup(w)) tmpToSpreadG.put(nextNode, step + 1);
								else tmpToSpread.put(nextNode, step + 1);
							}
						}
					}

					if(isGroup(u.id)) {
						throw new IllegalArgumentException("error: cannot be a group.");
					}
				}


				Object2IntOpenHashMap<NodeInfo> tmpS = toSpread;
				toSpread = tmpToSpread;
				tmpToSpread = tmpS;
				tmpToSpread.clear();
				tmpS = toSpreadG;
				toSpreadG =  tmpToSpreadG;
				tmpToSpreadG = tmpS;
				tmpToSpreadG.clear();

			}

			IntOpenHashSet tmp = q;
			q = tmpQ;
			tmpQ = tmp;
			tmpQ.clear();
			ite++;
		}

		if(stateRG == PACTIVE) {
			return 1;
		}
		else if (stateRG == INACTIVE) {
			q = new IntOpenHashSet();
			tmpQ = new IntOpenHashSet();
			toSpread = new Object2IntOpenHashMap<>();
			toSpreadG = new Object2IntOpenHashMap<>();
			tmpToSpread = new Object2IntOpenHashMap<>();
			tmpToSpreadG = new Object2IntOpenHashMap<>();
			q.add(root);
			NodeInfo rootNode = new NodeInfo(root);
			Rev2NextMap.remove(root);
			Rev2NextMap.put(root, rootNode);
			ite = 0;
			maxIte = nodeSize;
			while (!q.isEmpty() && ite <= maxIte) {
				for (int u:q) {
					if (isGroup(u)) {
						if((nv = NReverse.get(u)) == -1) {
							nv = rws.randomNode(u - nodeSize);
							NReverse.put(u, nv);
						}
						if((pv = PReverse.get(u)) == -1) {
							pv = rws.randomNode(u - nodeSize);
							PReverse.put(u, pv);
						}
						reverse(u, nv ,pv, Rev2NextMap, tmpQ, toSpreadG, toSpread, approveMap);
					} else {
						if (CNode.contains(u)) {
							nodeInfo = Rev2NextMap.get(u);
							nodeInfo.activeTimeN = 0;
							toSpread.put(nodeInfo, 0);
						}
						else if (PNode.contains(u)) {
							nodeInfo = Rev2NextMap.get(u);
							nodeInfo.activeTimeP = 0;
							toSpread.put(nodeInfo, 0);
						} else {
							if((nv = NReverse.get(u)) == -1) {
								int nEdges = getNEdges(u);
								k = r.nextInt(nEdges);
								nv = getNeighbor(u, k);
								NReverse.put(u, nv);
							}
							if((pv = PReverse.get(u)) == -1) {
								int nEdges = getNEdges(u);
								k = r.nextInt(nEdges);
								pv = getNeighbor(u, k);
								PReverse.put(u, pv);
							}
							reverse(u, nv, pv, Rev2NextMap, tmpQ, toSpread, toSpread, approveMap);
						}
					}
				}

				int minStep = 0;
				int step = minStep;
				while (!toSpread.isEmpty() || !toSpreadG.isEmpty()) {
					step = minStep;
					minStep = nodeSize;
					NodeInfo nextNode;
					for (Object2IntMap.Entry<NodeInfo> e: toSpreadG.object2IntEntrySet()) {
						int i = e.getIntValue();
						NodeInfo u = e.getKey();
						int stateG = INACTIVE;
						if (i > step) {
							if(i < minStep) minStep = i;
							tmpToSpreadG.put(u, i);
							continue;
						}
						if(u.activeTimeP > u.activeTimeN) {
							stateG = NACTIVE;
						} else if (u.activeTimeN > u.activeTimeP) {
							stateG = PACTIVE;
						} else if (u.activeTimeP != MAX_STEP) {
							if (u.activeOne == -1) {
								u.activeOne = r.nextInt(2);
							}
							stateG = u.activeOne == 0 ? NACTIVE : PACTIVE;
						} else {
							throw new IllegalArgumentException("Unknown error.");
						}

						IntArrayList Next = u.NextN;
						if(stateG == PACTIVE) {
							for (int w:Next) {
								nextNode = Rev2NextMap.get(w);
								nextNode.activeTimeG = step;
								if (nextNode.activeTimeP > step) {
									nextNode.activeTimeP = step;
									toSpread.put(nextNode, step);
								}
							}
						} else {
							for (int w:Next) {
								nextNode = Rev2NextMap.get(w);
								nextNode.activeTimeG = -step;
								if(nextNode.activeTimeN > step) {
									nextNode.activeTimeN = step;
									toSpread.put(nextNode, step);
								}
							}
						}

						if(!isGroup(u.id)) {
							throw new IllegalArgumentException("error: should be a group.");
						}
					}

					for (Object2IntMap.Entry<NodeInfo> e: toSpread.object2IntEntrySet()) {
						int i = e.getIntValue();
						NodeInfo u = e.getKey();
						if (i > step) {
							if(i < minStep) minStep = i;
							tmpToSpread.put(u, i);
						}
					}

					for (Object2IntMap.Entry<NodeInfo> e: toSpread.object2IntEntrySet()) {
						int i = e.getIntValue();
						NodeInfo u = e.getKey();
						int state = INACTIVE;
						if (i > step) {
							continue;
						}

						if (u.activeTimeP == u.activeTimeN) {
							if(u.activeTimeP != step) {
								if (u.activeTimeG == -step) {
									state = NACTIVE;
								} else if (u.activeTimeG == step) {
									state = PACTIVE;
								} else {
									throw new IllegalArgumentException("Unknown error.");
								}
							} else if (u.activeOne == -1) {
								if(u.activeTimeG == u.activeTimeP) u.activeOne = 1;
								else if(u.activeTimeG == -u.activeTimeN) u.activeOne = 0;
								else u.activeOne = r.nextInt(2);
								state = u.activeOne == 0 ? NACTIVE : PACTIVE;
							} else {
								state = u.activeOne == 0 ? NACTIVE : PACTIVE;
							}
						} else if(u.activeTimeP < u.activeTimeN) {
							if(u.activeTimeP == step) {
								state = PACTIVE;
							} else if (u.activeTimeG == -step) {
								state = NACTIVE;
							}
						} else if (u.activeTimeN < u.activeTimeP) {
							if(u.activeTimeN == step) {
								state = NACTIVE;
							} else if (u.activeTimeG == step) {
								state = PACTIVE;
							}
						} else{
							continue ;
						}
						if(u.id == root) {
							if (state == PACTIVE) return 1;
							return 0;
						}

						if(state == PACTIVE) {
							IntArrayList Next = u.NextP;
							for (int w:Next) {
								nextNode = Rev2NextMap.get(w);
								if(nextNode.activeTimeP > step + 1) {
									nextNode.activeTimeP = step + 1;
									minStep = step + 1;
									if(nextNode.activeTimeN <= step) continue;
									if(isGroup(w)) tmpToSpreadG.put(nextNode, step + 1);
									else tmpToSpread.put(nextNode, step + 1);
								}
							}
						} else {
							IntArrayList Next = u.NextN;
							for (int w:Next) {
								nextNode = Rev2NextMap.get(w);
								if(nextNode.activeTimeN > step + 1) {
									nextNode.activeTimeN = step + 1;
									minStep = step + 1;
									if(nextNode.activeTimeP <= step) continue;
									if(isGroup(w)) tmpToSpreadG.put(nextNode, step + 1);
									else tmpToSpread.put(nextNode, step + 1);
								}
							}
						}

						if(isGroup(u.id)) {
							throw new IllegalArgumentException("error: cannot be a group.");
						}
					}

					Object2IntOpenHashMap<NodeInfo> tmpS = toSpread;
					toSpread = tmpToSpread;
					tmpToSpread = tmpS;
					tmpToSpread.clear();
					tmpS = toSpreadG;
					toSpreadG =  tmpToSpreadG;
					tmpToSpreadG = tmpS;
					tmpToSpreadG.clear();

				}

				IntOpenHashSet tmp = q;
				q = tmpQ;
				tmpQ = tmp;
				tmpQ.clear();
				ite++;
			}
		}

		return 0;
	}

	private boolean isReachable(int root, Int2IntOpenHashMap approveMap, Int2IntOpenHashMap PReverse, Int2IntOpenHashMap NReverse,
								IntOpenHashSet PNode, int rootGroup) {
		IntOpenHashSet q = new IntOpenHashSet();
		IntOpenHashSet tmpQ = new IntOpenHashSet();
		if(rootGroup != -1) {
			q.add(rootGroup);
		}
		int nv,pv,k;
		IntOpenHashSet R = new IntOpenHashSet();
		q.add(root);
		boolean reachable = false;
		int group;
		WhileURR:
		while(!q.isEmpty()) {
			for (int i:q) {
				if(isGroup(i)) {
					if((nv = NReverse.get(i)) == -1) {
						nv = rws.randomNode(i - nodeSize);
						NReverse.put(i, nv);
					}
					if((pv = PReverse.get(i)) == -1) {
						pv = rws.randomNode(i - nodeSize);
						PReverse.put(i, pv);
					}
					if(PNode.contains(pv)) {
						reachable = true;
						break WhileURR;
					}
					if(!CNode.contains(nv)) {
						if(!CNode.contains(pv) && !R.contains(pv)) {
							tmpQ.add(pv);
							R.add(pv);
						}
					}
				}
				else if (PNode.contains(i)) {
					reachable = true;
					break WhileURR;
				}
				else if (!CNode.contains(i)) {
					if((nv = NReverse.get(i)) == -1) {
						int nEdges = getNEdges(i);
						k = r.nextInt(nEdges);
						nv = getNeighbor(i, k);
						NReverse.put(i, nv);
					}
					if((pv = PReverse.get(i)) == -1) {
						int nEdges = getNEdges(i);
						k = r.nextInt(nEdges);
						pv = getNeighbor(i, k);
						PReverse.put(i, pv);
					}
					if(!CNode.contains(nv)) {
						if(!R.contains(pv)) {
							tmpQ.add(pv);
							R.add(pv);
						}
                    } else {
						if(PNode.contains(pv)) {
							reachable = true;
							break WhileURR;
						}
                    }
                    group = getGroupOfNode(pv, approveMap);
                    if(group != -1 && !R.contains(group)) {
                        tmpQ.add(group);
                        R.add(group);
                    }
                }
			}
			IntOpenHashSet tmp = q;
			q = tmpQ;
			tmpQ = tmp;
			tmpQ.clear();
		}
		return reachable;
	}

	private void reverse(int u, int nv, int pv, Int2ObjectOpenHashMap<NodeInfo> Rev2NextMap, IntOpenHashSet tmpQ,
						 Object2IntOpenHashMap<NodeInfo> toSpread, Object2IntOpenHashMap<NodeInfo> toSpread0, Int2IntOpenHashMap approveMap) {
		NodeInfo nodeInfo;
		int activeTime;

		nodeInfo = Rev2NextMap.get(nv);
		if(nodeInfo == null) {
			nodeInfo = new NodeInfo(nv);
			nodeInfo.NextN.add(u);
			putReverse(Rev2NextMap, nv, nodeInfo, tmpQ, toSpread0, approveMap);
		} else {
			nodeInfo.NextN.add(u);
			activeTime = nodeInfo.activeTimeN;
			if(activeTime != MAX_STEP) {
				NodeInfo cur = Rev2NextMap.get(u);
				if(nodeInfo.activeTimeP > activeTime || (nodeInfo.activeTimeP == activeTime && nodeInfo.activeOne == 0)) {
					if(cur.activeTimeN > activeTime + 1) {
						cur.activeTimeN = activeTime + 1;
						if (cur.activeTimeN <= cur.activeTimeP) {
							toSpread.put(cur, cur.activeTimeN);
						}
					}
				} else if (nodeInfo.activeTimeG < 0) {
					if(cur.activeTimeN > -nodeInfo.activeTimeG + 1) {
						cur.activeTimeN = -nodeInfo.activeTimeG + 1;
						if (cur.activeTimeN <= cur.activeTimeP) {
							toSpread.put(cur, cur.activeTimeN);
						}
					}
				}
			}
		}
		nodeInfo = Rev2NextMap.get(pv);
		if(nodeInfo == null) {
			nodeInfo = new NodeInfo(pv);
			nodeInfo.NextP.add(u);
			putReverse(Rev2NextMap, pv, nodeInfo, tmpQ, toSpread0, approveMap);
		} else {
			nodeInfo.NextP.add(u);
			activeTime = nodeInfo.activeTimeP;
			if(activeTime != MAX_STEP) {
				NodeInfo cur = Rev2NextMap.get(u);
				if(nodeInfo.activeTimeN > activeTime || (nodeInfo.activeTimeN == activeTime && nodeInfo.activeOne == 1)) {
					if(cur.activeTimeP > activeTime + 1) {
						cur.activeTimeP = activeTime + 1;
						if (cur.activeTimeP <= cur.activeTimeN) {
							toSpread.put(cur, cur.activeTimeP);
						}
					}
				} else if (nodeInfo.activeTimeG > 0) {
					if(cur.activeTimeP > nodeInfo.activeTimeG + 1) {
						cur.activeTimeP = nodeInfo.activeTimeG + 1;
						if (cur.activeTimeP <= cur.activeTimeN) {
							toSpread.put(cur, cur.activeTimeP);
						}
					}
				}
			}
		}
	}

	private void putReverse(Int2ObjectOpenHashMap<NodeInfo> Rev2NextMap, int nv, NodeInfo nodeInfo, IntOpenHashSet tmpQ,
							Object2IntOpenHashMap<NodeInfo> toSpread, Int2IntOpenHashMap approveMap) {
		int group;
		Rev2NextMap.put(nv, nodeInfo);
		tmpQ.add(nv);
		group = getGroupOfNode(nv, approveMap);
		if (group != -1) {
			NodeInfo groupInfo = Rev2NextMap.get(group);
			if (groupInfo == null) {
				groupInfo = new NodeInfo(group);
				Rev2NextMap.put(group, groupInfo);
				tmpQ.add(group);
			} else if (groupInfo.activeTimeN != MAX_STEP || groupInfo.activeTimeP != MAX_STEP) {
				if(groupInfo.activeTimeP > groupInfo.activeTimeN) {
					nodeInfo.activeTimeG = -groupInfo.activeTimeN;
					nodeInfo.activeTimeN = groupInfo.activeTimeN;
					toSpread.put(nodeInfo, nodeInfo.activeTimeN);
				} else if (groupInfo.activeTimeN > groupInfo.activeTimeP) {
					nodeInfo.activeTimeG = groupInfo.activeTimeP;
					nodeInfo.activeTimeP = groupInfo.activeTimeP;
					toSpread.put(nodeInfo, nodeInfo.activeTimeP);
				} else {
					if (groupInfo.activeOne == -1) {
						groupInfo.activeOne = r.nextInt(2);
					}
					if (groupInfo.activeOne == 0) {
						nodeInfo.activeTimeG = -groupInfo.activeTimeN;
						nodeInfo.activeTimeN = groupInfo.activeTimeN;
						toSpread.put(nodeInfo, nodeInfo.activeTimeN);
					} else {
						nodeInfo.activeTimeG = groupInfo.activeTimeP;
						nodeInfo.activeTimeP = groupInfo.activeTimeP;
						toSpread.put(nodeInfo, nodeInfo.activeTimeP);
					}
				}
			}
			groupInfo.NextN.add(nv);
		}
	}

	private int getGroupOfNode(int v, Int2IntOpenHashMap approveMap) {
		if(isGroup(v) || !groupApprove(v, approveMap)) {
			return -1;
		}
		return groupOfNode[v] + nodeSize;
	}

	/**
	 * return if node accept the group consensus
	 */
	private boolean groupApprove(int v, Int2IntOpenHashMap approveMap) {
		int i = approveMap.get(v);
		if(i == -1) {
			if(r.nextDouble() > lam[v]) {
				approveMap.put(v, 0);
				return false;
			} else {
				approveMap.put(v, 1);
				return true;
			}
		} else {
			return i == 1;
		}
	}

	private static class NodeInfo {
		public int id;
		public int activeTimeN;
		public int activeTimeP;
		public int activeTimeG;
		public int activeOne;
		public IntArrayList NextN;
		public IntArrayList NextP;

		public NodeInfo(int id) {
			this.id = id;
			activeTimeN = MAX_STEP;
			NextN = new IntArrayList(4);
			activeTimeP = MAX_STEP;
			NextP = new IntArrayList(4);
			activeTimeG = 0;
			activeOne = -1;
		}

    }

}
