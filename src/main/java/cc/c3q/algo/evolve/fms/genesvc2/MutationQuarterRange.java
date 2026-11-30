package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.Arrays;
import java.util.List;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSResource;
import org.jgap.Configuration;
import org.jgap.FitnessFunction;
import org.jgap.IChromosome;
import org.jgap.Population;
import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import cc.c3q.algo.evolve.fms.svc.FatigueFeasibility;

public class MutationQuarterRange extends MutationConcurrentOperator
{
	private static final long serialVersionUID = -1964064128224206093L;
	public final double range;
	public MutationQuarterRange(Configuration conf, FMSGeneTool geneTool)
	{
		this(conf, geneTool, 0.25d);
	}
	public MutationQuarterRange(Configuration conf, FMSGeneTool geneTool, double range)
	{
		super(conf, geneTool);
		this.range = range;
	}

	@Override
	public void operate(final Population a_population, @SuppressWarnings("rawtypes") final List a_candidateChromosomes)
	{
		long time = System.currentTimeMillis();
		int inSize = a_candidateChromosomes.size();
		
		super.operate(a_population, a_candidateChromosomes);
		
		int outSize = a_candidateChromosomes.size();
		System.out.println(String.format("MutationQuarterRange: %d %d %dms", inSize, outSize, System.currentTimeMillis()-time));
	}
	
	@Override
	public void operate(IChromosome chromosome, ThreadCache cc)
	{
		operate(chromosome);
	}
	public void operate(IChromosome chromosome)
	{
		FixedShortGeneImpl gene = (FixedShortGeneImpl) chromosome.getGene(geneOperateIndex);
		
		short[] g = gene.mappingAllele();
		if(g.length%3 != 0) throw new IllegalStateException("The gene length is not triple");//.
		
		operateLeft(g);
		
		chromosome.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
	}

	protected void operateLeft(final short[] g)
	{
		//操作左半部分基因，也就是资源号部分，选取小于1/4数量的基因在可取范围内进行随机突变
		//三短编码 操作中间部分基因
		final int segP = g.length/3;
		FMSGeneTool ge = this.geneTool;
		RandomGenerator rg = this.conf.getRandomGenerator();

		int len = (int) (segP * range);
		Boolean ismate[] = new Boolean[segP];
		Arrays.fill(ismate, 0, len, Boolean.TRUE);
		Arrays.fill(ismate, len, ismate.length, Boolean.FALSE);
		Util.cardShuffling(rg, ismate);

		int[] steps = new int[exists.length];
		for(int i=0; i<ismate.length; i++)
		{
			short part_id = g[ge.oG(i)];
			int step = steps[part_id]++;
			step += geneTool.partManager.getPartStartProcess(part_id);

			int size = geneTool.getPartInfo(part_id).processes.get(step).operations.size();
			if(ismate[i].booleanValue())
			{
				g[ge.mG(i)] = (short) rg.nextInt(size);
				FMSOperation operation = geneTool.getPartInfo(part_id).processes.get(step)
						.operations.get(g[ge.mG(i)]);
				FMSResource dev = geneTool.deviceManager.getDevice(operation.i_device);
				g[ge.wG(i)] = (short) FatigueFeasibility.pickAdmissibleWorkerIndex(rg, dev, operation);
			}

		}
	}
}
