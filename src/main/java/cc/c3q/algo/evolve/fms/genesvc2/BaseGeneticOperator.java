package cc.c3q.algo.evolve.fms.genesvc2;

import org.jgap.Configuration;
import org.jgap.GeneticOperator;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

public abstract class BaseGeneticOperator implements GeneticOperator
{
	private static final long serialVersionUID = 3234652876445094456L;
	
	protected volatile int geneLength = 0;
	protected int geneOperateIndex = 0;
	protected boolean[] exists = null;
	protected short[] existPartId = null;
	
	protected final Configuration conf;
	protected final FMSGeneTool geneTool;
	public BaseGeneticOperator(Configuration conf, FMSGeneTool geneTool)
	{
		this.conf = conf;
		this.geneTool = geneTool;
		
		setGeneOperateIndex(0);
	}
	
	public int getGeneOperateIndex()
	{
		return this.geneOperateIndex;
	}
	public void setGeneOperateIndex(int index)
	{
		FixedShortGeneImpl gene = (FixedShortGeneImpl) this.conf.getSampleChromosome().getGene(index);
		short[] genes = gene.mappingAllele();
		int partCount = geneTool.partManager.getPartCount();
		
		boolean[] exists = new boolean[partCount];
		for(int i=genes.length/3*2; i<genes.length; i++) exists[genes[i]] = true;
		
		int existPartCount = 0;
		for(int i=0; i<exists.length; i++) if(exists[i]) existPartCount++;
		short[] existPartId = new short[existPartCount];
		for(short p=0,i=0; i<exists.length; i++) if(exists[i]) existPartId[p++]=i;
		
		this.exists = exists;
		this.existPartId = existPartId;
		this.geneLength = genes.length;
		this.geneOperateIndex = index;
	}
}
