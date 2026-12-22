package source;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

public class CalculateRecognition {
    public static void main(String[] args) throws IOException, ClassNotFoundException {

        ArgsParser parser = new ArgsParser("new network with recognition as node weight.")
                .addArgument("networkFile", "n", "file name of network", true)
                .addArgument("clusterFile", "c", "file name of cluster", true)
                .addArgument("inputFileName", "f", "network edges with similarity", true);

        parser.parse(args);
        String inputFileName = parser.getString("inputFileName");
        String netFile = parser.getString("networkFile");
        String cluFile = parser.getString("clusterFile");
        Path filePath = Paths.get(netFile);
        String fileDir = filePath.getParent().toString();
        Network network_sim = ModularityOptimizer.readInputFile(inputFileName, 1, " ");
        Network network = Network.load(netFile);
        if(network.nNodes == network_sim.nNodes && network.getNEdges() == network_sim.getNEdges()){
            network.edgeWeight = network_sim.edgeWeight;
        }
        else {
            System.out.println("error: not the same network.");
            System.exit(1);
        }

        Clustering clustering = Clustering.load(cluFile);
        for (int i = 0; i < network.nNodes; i++) {
            int group = clustering.getCluster(i);
            int nNeighbors = 0;
            double weight = 0.0;
            for (int j = network.firstNeighborIndex[i]; j < network.firstNeighborIndex[i+1]; j++) {
                int neighbor = network.neighbor[j];
                if(clustering.getCluster(neighbor) == group){
                    weight += network.edgeWeight[j];
                    nNeighbors++;
                }
            }
            if(nNeighbors == 0) {
                nNeighbors = network.firstNeighborIndex[i+1] - network.firstNeighborIndex[i] + 1;
                network.nodeWeight[i] = 1.0 / nNeighbors;
            } else {
                network.nodeWeight[i] = weight / nNeighbors;
            }
        }
        network.save(Paths.get(fileDir, netFile + "_similarity").toString());
    }

}
