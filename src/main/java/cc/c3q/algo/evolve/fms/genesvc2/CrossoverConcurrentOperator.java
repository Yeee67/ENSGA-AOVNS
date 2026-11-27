package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.List;

import org.jgap.Configuration;
import org.jgap.IChromosome;
import org.jgap.Population;

import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

public abstract class CrossoverConcurrentOperator extends ConcurrentGeneticOperator
{
	private static final long serialVersionUID = 4631840620983085486L;
	
	public volatile double operateRate = 1.0d;
	public CrossoverConcurrentOperator(Configuration conf, FMSGeneTool geneTool)
	{
		super(conf, geneTool);
	}
	
	@Override
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public void operate(Population a_population, List a_candidateChromosomes)
	{
		//此时的 population 的前 Conf.PopulationSize 个为本轮进化的父代种群，后面的全为本轮生成的子代
		int size = Math.min(this.conf.getPopulationSize(), a_population.size());
		size = (int) (size*this.operateRate) &~0x1;	// size 需要保证为偶数
		
		IChromosome[] chromosomes = new IChromosome[a_population.size()];	
		chromosomes = a_population.getChromosomes().toArray(chromosomes);
		Util.cardShuffling(this.conf.getRandomGenerator(), chromosomes, size);
		
		geneTool.threadManager.setQueue(queue);
		int count = 0;
		for(int i=0; i<size; i+=2)
		{
			QueueBuffer buffer = queue.pool.alloc();
			buffer.operator = this;
			buffer.in1 = chromosomes[i];
			buffer.in2 = chromosomes[i+1];
			queue.inPush(buffer);
			count++;
		}
		try {
			while(count-- != 0)
			{
				QueueBuffer buffer = queue.donePoll();
				a_candidateChromosomes.add(buffer.out1);
				a_candidateChromosomes.add(buffer.out2);
				queue.pool.free(buffer);
			}
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
