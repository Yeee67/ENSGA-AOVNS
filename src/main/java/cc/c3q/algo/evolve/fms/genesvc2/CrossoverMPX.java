package cc.c3q.algo.evolve.fms.genesvc2;

import cc.c3q.algo.evolve.fms.assemble.svc.AbPartTimetable;
import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import org.jgap.*;

import java.util.*;

public class CrossoverMPX extends CrossoverConcurrentOperator {
	private static final long serialVersionUID = 3506102436644575741L;

	public CrossoverMPX(Configuration conf, FMSGeneTool geneTool) {
		super(conf, geneTool);
	}

	@Override
	public void operate(final Population a_population, @SuppressWarnings("rawtypes") final List a_candidateChromosomes) {
		long time = System.currentTimeMillis();
		int inSize = a_candidateChromosomes.size();

		super.operate(a_population, a_candidateChromosomes);

		int outSize = a_candidateChromosomes.size();
		//System.out.println(String.format("CrossoverMPX: %d %d %dms", inSize, outSize, System.currentTimeMillis() - time));
	}

	@Override
	public void operate(IChromosome chromosome1, IChromosome chromosome2, ThreadCache cc) {
		FixedShortGeneImpl gs1 = (FixedShortGeneImpl) chromosome1.getGene(geneOperateIndex);
		FixedShortGeneImpl gs2 = (FixedShortGeneImpl) chromosome2.getGene(geneOperateIndex);

		short[] g1 = gs1.mappingAllele(), g2 = gs2.mappingAllele();
		if (g1.length != g2.length) throw new IllegalStateException("The two genes are of different lengths");
		if (g1.length % 3 != 0) throw new IllegalStateException("The gene length cannot be triple");

		short[] c1 = cc.temps[1], c2 = cc.temps[2];
		// 生成拓扑排序缓存
		TopoCache cache1 = buildTopoCache(g1);
		TopoCache cache2 = buildTopoCache(g2);

		operateRight(g1, g2, c1,c2);
		System.arraycopy(c1, 0, g1, 0, g1.length);
		System.arraycopy(c2, 0, g2, 0, g2.length);

		chromosome1.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
		chromosome2.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);


	}

	public void operateRight(short[] g1, short[] g2, short[] c1, short[] c2) {
		final int mid = g1.length / 3, len = g1.length;
		RandomGenerator rg = this.conf.getRandomGenerator();

		Arrays.fill(c1, (short) -1);  // Mark as uninitialized.
		Arrays.fill(c2, (short) -1);

		// Assign parts to groups based on the 'choose' array
		boolean choose[] = exists.clone();
		for (int i = 0; i < choose.length; i++) if (choose[i]) choose[i] = rg.nextBoolean();

		//将已放入的工件存入set
		Set<Short> addedParts1 = new HashSet<>();
		Set<Short> addedParts2 = new HashSet<>();

		//建立拓扑排序的缓存
		TopoCache cache1 = buildTopoCache(g1);
		TopoCache cache2 = buildTopoCache(g2);

		//Copy chromosomes based on choosing.
		for (short part : cache1.topoOrder) {
			if (choose[part]&&canAddToChild(part,new ArrayList<>(),cache1.dependencies)) {
				copyPartToChromosome(g1, part, c1, mid);
				addedParts1.add(part);
			}
		}
		for (short part : cache2.topoOrder) {
			if (choose[part]&&canAddToChild(part,new ArrayList<>(),cache2.dependencies)) {
				copyPartToChromosome(g2, part, c2, mid);
				addedParts2.add(part);
			}
		}
		// 2.  Fill the remaining slots in the child chromosomes with the parts from the other parent, respecting assembly constraints.
		fillRemainingChromosome(g1, c2, addedParts1, mid,cache1);
		fillRemainingChromosome(g2, c1, addedParts2, mid,cache2);
//		System.out.println("g1"+Arrays.toString(g1));System.out.println("g2"+Arrays.toString(g2));
//		System.out.println("c1"+Arrays.toString(c1));System.out.println("c2"+Arrays.toString(c2));
	}

	private void copyPartToChromosome(short[] sourceChromosome, short part, short[] destChromosome, int mid) {
		final int len = sourceChromosome.length;
		int destIndex = 2 * mid;  //Where we start filling parts.

		Map<Short, List<Integer>> indexMap = buildPartIndexMap(sourceChromosome, mid);
		List<Integer> indices = indexMap.get(part);

		if (indices == null || indices.isEmpty()) return;  // Part not found.

		for (int sourceIndex : indices) {
			// Find the next available location in the destination chromosome.
			while (destIndex < destChromosome.length && destChromosome[destIndex] != -1) {
				destIndex++;
			}

			if (destIndex >= destChromosome.length) return;  // Destination chromosome full.

			destChromosome[destIndex] = part;
			destChromosome[destIndex - mid] = sourceChromosome[sourceIndex - mid];    // copy machine
			destChromosome[destIndex - 2 * mid] = sourceChromosome[sourceIndex - 2 * mid]; // copy worker
			destIndex++;

		}
	}

	private void fillRemainingChromosome(short[] sourceChromosome, short[] destChromosome, Set<Short> excludeParts, int mid,TopoCache cache) {
		final int len = sourceChromosome.length;
		int destIndex = 2 * mid;
		List<Short> usedPart = new ArrayList<>();
		//Build indexMap
		Map<Short, List<Integer>> indexMap = buildPartIndexMap(sourceChromosome, mid);

		List<Short> parts = cache.topoOrder;
		for (short part :parts) {
			if (!excludeParts.contains(part)&&!usedPart.contains(part)) {
				List<Integer> indices = indexMap.get(part);

				while (destIndex < destChromosome.length && destChromosome[destIndex] != -1) {
					destIndex++;
				}
				if(indices == null) continue;

				for (int sourceIndex : indices) {
					while (destIndex < destChromosome.length && destChromosome[destIndex] != -1) {
						destIndex++;
					}
					if(destIndex>= destChromosome.length) break;
					destChromosome[destIndex] = part;
					destChromosome[destIndex - mid] = sourceChromosome[sourceIndex - mid];
					destChromosome[destIndex - 2 * mid] = sourceChromosome[sourceIndex - 2 * mid];
					destIndex++;
				}
			}
		}
	}

	// 拓扑排序数据结构
	private static class TopoCache {
		Map<Short, Integer> inDegree = new HashMap<>();
		Map<Short, List<Short>> dependencies;
		List<Short> topoOrder = new ArrayList<>();
	}
	private TopoCache buildTopoCache(short[] gene) {
		final int len = gene.length, mid = len / 3;
		AbPartTimetable timetable = (AbPartTimetable) geneTool.pTimetable;
		TopoCache cache = new TopoCache();

		// 建立依赖图
		cache.dependencies = new HashMap<>();
		if (timetable.aBGraph != null) {
			for (Map.Entry<Short, Set<Short>> entry : timetable.aBGraph.entrySet()) {
				Short key = entry.getKey();
				Set<Short> value = entry.getValue();
				if (value != null) {
					cache.dependencies.put(key, new ArrayList<>(value)); // Copy to avoid modification
				} else {
					cache.dependencies.put(key, new ArrayList<>()); // Empty list if null
				}
			}
		}

		// 初始化入度表
		for (short part : cache.dependencies.keySet()) {
			cache.inDegree.put(part, cache.dependencies.get(part).size());
		}
		Set<Short> processed = new HashSet<>();
		for (int i = 2 * mid; i < len; i++) {
			short part = gene[i];
			if (!processed.contains(part)) {
				cache.topoOrder.add(part);
				processed.add(part);
			}
		}
		return cache;
	}
	private boolean canAddToChild(short part, List<Short> current, Map<Short, List<Short>> dependencies) {
		if (dependencies.containsKey(part)) {
			List<Short> deps = dependencies.get(part);
			if (deps != null) {
				return current.containsAll(deps);
			}
		}
		return true; // If no dependencies, can always add
	}
	private Map<Short, List<Integer>> buildPartIndexMap(short[] gene, int mid) {
		Map<Short, List<Integer>> map = new HashMap<>();
		for (int i = 2 * mid; i < gene.length; i++) {
			short part = gene[i];
			map.computeIfAbsent(part, k -> new ArrayList<>()).add(i);
		}
		return map;
	}
}

