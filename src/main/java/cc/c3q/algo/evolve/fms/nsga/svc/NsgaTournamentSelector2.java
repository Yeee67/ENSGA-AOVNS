package cc.c3q.algo.evolve.fms.nsga.svc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.jgap.Configuration;
import org.jgap.IChromosome;
import org.jgap.Population;

import cc.c3q.algo.evolve.fms.genesvc.FMSUniqueSelector.ChromosomeContainer;
import cc.c3q.algo.evolve.fms.genesvc2.NTournamentSelector;
import gnu.trove.THashSet;

public class NsgaTournamentSelector2 extends NTournamentSelector
{
	private static final long serialVersionUID = -7503192616386573601L;

	public NsgaTournamentSelector2(Configuration a_config)
	{
		super(a_config);
	}
	
	@Override
	public void select(int a_howManyToSelect, Population a_from_population, Population a_to_population)
	{
		long time = System.currentTimeMillis();
		doubletteCheck(a_from_population.getChromosomes());
		
		ArrayList<IChromosome> paretoBest = new ArrayList<IChromosome>(a_from_population.size());
		ArrayList<IChromosome> normals = new ArrayList<IChromosome>(a_from_population.size());
		int removed = splitParetoBest(a_from_population.getChromosomes(), paretoBest, normals);

		IChromosome[] lossers = null;
		int bsize = paretoBest.size(), nsize = normals.size();
		if(a_howManyToSelect <= bsize) {
			lossers = new IChromosome[bsize - a_howManyToSelect];
			super.select(a_howManyToSelect, paretoBest, a_to_population.getChromosomes(), lossers);
		} else {
			a_to_population.getChromosomes().addAll(paretoBest);
			a_howManyToSelect -= bsize;

			lossers = new IChromosome[nsize - a_howManyToSelect];
			super.select(a_howManyToSelect, normals, a_to_population.getChromosomes(), lossers);
		}
		for(IChromosome c : lossers) c.cleanup();
		Arrays.fill(lossers, null);
		
		System.out.println(String.format("Selector2-ed: %d %d %d %d %d %dms", removed, bsize, nsize, a_to_population.size(), lossers.length, System.currentTimeMillis()-time));
	}
	
	public static int splitParetoBest(List<IChromosome> chromosomes, List<IChromosome> paretoBest, List<IChromosome> normals)
	{
		int removed = 0;
		THashSet<ChromosomeContainer> set = new THashSet<ChromosomeContainer>(chromosomes.size());
		for(IChromosome c : chromosomes)
		{
			if(NsgaBulkFitness2.isParetoBest(c)) {
				if(!set.add(new ChromosomeContainer(c))) {
					c.cleanup();
					removed++;
				}
			} else {
				normals.add(c);
			}
		}
		for(ChromosomeContainer c : set) paretoBest.add(c.chromosome);
		set.clear();
		return removed;
	}
	
	protected static void doubletteCheck(List<IChromosome> chromosomes)
	{
		THashSet<ChromosomeKey> set = new THashSet<ChromosomeKey>(chromosomes.size());
		for(IChromosome c : chromosomes)
		{
			ChromosomeKey key = new ChromosomeKey(c);
			if(!set.add(key)) throw new IllegalArgumentException("chromosomes should not be doublette");
		}
		set.clear();
	}
	
	protected static class ChromosomeKey
	{
		public final IChromosome chromosome;
		public ChromosomeKey(IChromosome chromosome)
		{
			Objects.requireNonNull(chromosome);
			this.chromosome = chromosome;
		}
		
		@Override
		public int hashCode()
		{
			return System.identityHashCode(chromosome);
		}
		@Override
		public boolean equals(Object obj)
		{
			if (this == obj) return true;
			if (obj == null) return false;
			if (getClass() != obj.getClass()) return false;
			
			ChromosomeKey other = (ChromosomeKey) obj;
			return chromosome == other.chromosome;
		}

		@Override
		public String toString() {
			return "ChromosomeKey [" + hashCode() + "]";
		}
	}
}
