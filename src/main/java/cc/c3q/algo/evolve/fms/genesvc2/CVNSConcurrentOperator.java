package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.List;

import org.jgap.*;

import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

public abstract class CVNSConcurrentOperator extends ConcurrentGeneticOperator
{
    private static final long serialVersionUID = -5714192182697867315L;

    public volatile double operateRate = 0.8d;///只有20%的解进行vns
    public CVNSConcurrentOperator(Configuration conf, FMSGeneTool geneTool)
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
        Util.getPartElement(chromosomes, size); //在这里取种群中除去前5%的size个个体

//        List<IChromosome> bestChromosomes = null;
//        try {
//            bestChromosomes = new Genotype(this.conf,a_population).getFittestChromosomes(size);
//        } catch (InvalidConfigurationException e) {
//            e.printStackTrace();
//        }

        geneTool.threadManager.setQueue(queue);
        int count = 0;
//        for (IChromosome chromosome : bestChromosomes) {
//            QueueBuffer buffer = queue.pool.alloc();
//            buffer.operator = this;
//            buffer.in1 = chromosome;
//            queue.inPush(buffer);
//            count++;
//        }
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
