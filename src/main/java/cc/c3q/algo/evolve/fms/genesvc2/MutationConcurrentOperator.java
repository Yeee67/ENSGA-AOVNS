package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.List;

import org.jgap.Configuration;
import org.jgap.IChromosome;
import org.jgap.Population;

import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

public abstract class MutationConcurrentOperator extends ConcurrentGeneticOperator
{
	private static final long serialVersionUID = -5714192182697867315L;

	public volatile double operateRate = 1.0d;
	public MutationConcurrentOperator(Configuration conf, FMSGeneTool geneTool)
	{
		super(conf, geneTool);
	}

	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void operate(Population a_population, List a_candidateChromosomes)
	{
		//此时的 population 的前 Conf.PopulationSize 个为本轮进化的父代种群，后面的全为本轮生成的子代
		int size = Math.min(this.conf.getPopulationSize(), a_population.size());
		size = (int) (size*this.operateRate);
		
		IChromosome[] chromosomes = new IChromosome[a_population.size()];	
		chromosomes = a_population.getChromosomes().toArray(chromosomes);
		Util.cardShuffling(this.conf.getRandomGenerator(), chromosomes, size);
		
		geneTool.threadManager.setQueue(queue);
		int count = 0;
		for(int i=0; i<size; i++)
		{
			QueueBuffer buffer = queue.pool.alloc();
			buffer.operator = this;
			buffer.in1 = chromosomes[i];
			queue.inPush(buffer);
			count++;
		}
		try {
			while(count-- != 0)
			{
				QueueBuffer buffer = queue.donePoll();
				a_candidateChromosomes.add(buffer.out1);
				queue.pool.free(buffer);
			}
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	@Override
	public void operate(IChromosome chromosome1, IChromosome chromosome2, ThreadCache cc)
	{
		operate(chromosome1, cc);
	}

	public abstract void operate(IChromosome chromosome, ThreadCache cc);
}
