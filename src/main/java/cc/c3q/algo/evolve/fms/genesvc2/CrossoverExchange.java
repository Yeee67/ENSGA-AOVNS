package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.List;

import org.jgap.Configuration;
import org.jgap.FitnessFunction;
import org.jgap.IChromosome;
import org.jgap.Population;
import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

public class CrossoverExchange extends CrossoverConcurrentOperator
{
	private static final long serialVersionUID = -4216398733678300514L;
	public CrossoverExchange(Configuration conf, FMSGeneTool geneTool)
	{
		super(conf, geneTool);
	}

	@Override
	public void operate(final Population a_population, @SuppressWarnings("rawtypes") final List a_candidateChromosomes)
	{
		long time = System.currentTimeMillis();
		int inSize = a_candidateChromosomes.size();
		
		super.operate(a_population, a_candidateChromosomes);
		
		int outSize = a_candidateChromosomes.size();
		System.out.println(String.format("CrossoverExchange: %d %d %dms", inSize, outSize, System.currentTimeMillis()-time));
	}
	
	@Override
	public void operate(IChromosome chromosome1, IChromosome chromosome2, ThreadCache cc)
	{
		operate(chromosome1, chromosome2);
	}
	public void operate(IChromosome chromosome1, IChromosome chromosome2)
	{
		FixedShortGeneImpl gs1 = (FixedShortGeneImpl) chromosome1.getGene(geneOperateIndex);
		FixedShortGeneImpl gs2 = (FixedShortGeneImpl) chromosome2.getGene(geneOperateIndex);
		
		short[] g1 = gs1.mappingAllele(), g2 = gs2.mappingAllele();
		if(g1.length != g2.length) throw new IllegalStateException("The two genes are of different lengths");
		if(g1.length%3 != 0) throw new IllegalStateException("The gene length cannot be Triple");
		
		this.operateLeft(g1, g2);				//使用新的资源编码层交叉方法
		
		chromosome1.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
		chromosome2.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
	}

	protected void operateLeft(short[] g1, short[] g2)
	{
		//三段编码  资源号部分，随机选择一个零件，将两个父代相应工序交换  对应机器和工人索引也交换
		final int mid = g1.length/3, len = g1.length;
		RandomGenerator rg = this.conf.getRandomGenerator();

		int select = rg.nextInt(existPartId.length);
		short selectPart = existPartId[select];
		for(int i=2*mid,p=2*mid; i<len; i++,p++)
		{
			while(g1[i] != selectPart) if(++i == len) return;
			while(g2[p] != selectPart) p++;

			short t = g1[i-mid]; g1[i-mid] = g2[p-mid]; g2[p-mid] = t;
			short t1 = g1[i-2*mid]; g1[i-2*mid] = g2[p-2*mid]; g2[p-2*mid] = t1;

		}
	}
}
