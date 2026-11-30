package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.List;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSResource;
import org.jgap.Configuration;
import org.jgap.FitnessFunction;
import org.jgap.IChromosome;
import org.jgap.Population;
import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import cc.c3q.algo.evolve.fms.svc.FatigueFeasibility;

public class MutationSinglePoint extends MutationConcurrentOperator
{
	private static final long serialVersionUID = -2904562409575396569L;
	public MutationSinglePoint(Configuration conf, FMSGeneTool geneTool)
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
		System.out.println(String.format("MutationSinglePoint: %d %d %dms", inSize, outSize, System.currentTimeMillis()-time));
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
		if(g.length%3 != 0) throw new IllegalStateException("The gene length is not  triple");//.
		
		operateLeft(g);
		
		chromosome.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
	}

	protected void operateLeft( short[] g)
	{
		//操作左半部分基因，也就是资源号部分，选取1个基因在可取范围内进行随机突变\
		//三层编码 操作中间部分基因和左边部分
		final int segP = g.length/3;
		FMSGeneTool ge = this.geneTool;
		RandomGenerator rg = this.conf.getRandomGenerator();

		int p = rg.nextInt(segP), step = 0;
		short part_id = g[ge.oG(p)];
		for(int i=0; i<p; i++) if(part_id == g[ge.oG(i)]) step++;
		step += geneTool.partManager.getPartStartProcess(part_id);

		int size = geneTool.getPartInfo(part_id).processes.get(step).operations.size();
		g[ge.mG(p)] = (short) rg.nextInt(size);


		FMSOperation operation = geneTool.getPartInfo(part_id).processes.get(step).operations.get(g[ge.mG(p)]);
		FMSResource dev = geneTool.deviceManager.getDevice(operation.i_device);
		g[ge.wG(p)] = (short) FatigueFeasibility.pickAdmissibleWorkerIndex(rg, dev, operation);
	}
}
