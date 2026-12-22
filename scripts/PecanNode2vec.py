import numpy as np
from pecanpy import pecanpy as node2vec
from pecanpy.rw import SparseRWGraph
from tqdm import tqdm
import os
import argparse


def parse_arguments():
    parser = argparse.ArgumentParser(description='Using PecanPy to calculate graph edge similarity')

    parser.add_argument('--file', type=str, required=True,
                        help='Input file path (format: "u v" per line)')
    parser.add_argument('--output', type=str, required=True,
                        help='Output file path')
    parser.add_argument('--walk_length', type=int, default=15,
                        help='Length of random walk (default: 15)')
    parser.add_argument('--num_walks', type=int, default=50,
                        help='Walk times of each node (default: 50)')
    parser.add_argument('--epochs', type=int, default=5,
                        help='Training epochs (default: 5)')
    parser.add_argument('--dim', type=int, default=64,
                        help='Embedded dimension (default: 64)')
    parser.add_argument('--workers', type=int, default=-1,
                        help='Number of parallel worker threads (-1=All CPUs, default: -1)')

    return parser.parse_args()

def process_edges(edge_path):
    edges = []
    max_node = 0
    with open(edge_path) as f:
        for line in tqdm(f, desc="Read edge data"):
            u, v = map(int, line.strip().split())
            max_node = max(max_node, u, v)
            edges.append((u, v))
    return edges, max_node


def build_pecan_graph(edge_path):
    graph = SparseRWGraph()
    graph.read_edg(edge_path,False,True,' ')

    return graph


def train_embeddings(args):
    model = node2vec.PreComp(
        p=1.0,
        q=1.0,
        workers=args.workers if args.workers > 0 else os.cpu_count(),
        verbose=True
    )
    model.read_edg(args.file, False, False, ' ')
    model.preprocess_transition_probs()

    emd = model.embed(dim=args.dim,
                      num_walks=args.num_walks,
                      walk_length=args.walk_length,
                      epochs= args.epochs,
                      verbose = True)

    return model, emd


def calculate_similarities(model, embeddings, edges, output_path):
    indexes = model._node_idmap
    with open(output_path, 'w') as f_out:
        for u, v in tqdm(edges, desc="Calculate similarity"):
            idx_u = indexes[str(u)]
            idx_v = indexes[str(v)]
            vec_u = embeddings[idx_u]
            vec_v = embeddings[idx_v]

            dot_product = np.dot(vec_u, vec_v)
            norm_u = np.linalg.norm(vec_u)
            norm_v = np.linalg.norm(vec_v)
            sim = dot_product / (norm_u * norm_v)

            f_out.write(f"{u} {v} {sim:.6f}\n")


def main():
    args = parse_arguments()
    print(f"Parameters:")
    print(f"  Input file: {args.file}")
    print(f"  Output file: {args.output}")
    print(f"  Walk length: {args.walk_length}")
    print(f"  Walk times: {args.num_walks}")
    print(f"  Epochs: {args.epochs}")
    print(f"  Dimension: {args.dim}")
    print(f"  Threads: {'All CPUs' if args.workers == -1 else args.workers}")

    edges, max_node = process_edges(args.file)
    print(f"Processing completed | Number of nodes: {max_node} | Number of edges: {len(edges)}")

    model, embeddings = train_embeddings(args)

    calculate_similarities(model, embeddings, edges, args.output)
    print(f"Save results to: {args.output}")

if __name__ == "__main__":
    main()