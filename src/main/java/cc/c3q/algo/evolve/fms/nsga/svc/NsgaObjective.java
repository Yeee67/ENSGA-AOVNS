package cc.c3q.algo.evolve.fms.nsga.svc;

import org.jgap.Gene;
import org.jgap.Genotype;
import org.jgap.IChromosome;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.PartTimetable;

public abstract class NsgaObjective
{
	public abstract NsgaObjective newInstance();
	public abstract PartTimetable getPartTimetable();
	public abstract IChromosome getFittestChromosome(Genotype population);
	public abstract double[] getCurrentObjective(PartTimetable ptb, int geneOperateIndex);
	
	public double[] getTotalObjective(IChromosome chromosome)
	{
		return getTotalObjective(chromosome, chromosome.getGenes().length-1);
	}
	public double[] getTotalObjective(IChromosome chromosome, int geneOperateIndex)
	{
		return getTotalObjective(chromosome, geneOperateIndex, getPartTimetable());
	}
	public double[] getTotalObjective(IChromosome chromosome, int geneOperateIndex, PartTimetable ptb)
	{
		ptb.reset();
		Gene[] gs = chromosome.getGenes();
		for(int k=0; k<=geneOperateIndex; k++)
		{
			short[] genes = ((FixedShortGeneImpl)gs[k]).mappingAllele();
			final int mid = genes.length/3;
			for(int i=0; i<mid; i++)
			{
				int i_part = genes[i+2*mid];
				int i_operation = genes[i+mid];
				int i_worker = genes[i];

				ptb.executeOrder(i_part, i_operation,i_worker);
			}
		}
		return getCurrentObjective(ptb, geneOperateIndex);
	}

	public int getBestFiWorkerIndex(short[] genes,PartTimetable ptb ){

		final int mid = genes.length/3;
		for(int i=0; i<mid; i++)
		{
			int i_part = genes[i+2*mid];
			int i_operation = genes[i+mid];
			int i_worker = genes[i];
			ptb.executeOrder(i_part, i_operation,i_worker);
		}
		return ptb.dTimetable.getWorkerTimetable().getBestFiWorkerIndex();
	}
	public double[] getTotalObjective(short[] genes, int geneOperateIndex, PartTimetable ptb)
	{
		ptb.reset();
		final int mid = genes.length/3;
		for(int i=0; i<mid; i++)
		{
			int i_part = genes[i+2*mid];
			int i_operation = genes[i+mid];
			int i_worker = genes[i];
			ptb.executeOrder(i_part, i_operation,i_worker);
		}

		return getCurrentObjective(ptb, geneOperateIndex);
	}
}
