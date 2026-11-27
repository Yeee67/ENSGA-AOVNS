package cc.c3q.algo.evolve.fms.nsga.svc;

import org.jgap.Genotype;
import org.jgap.IChromosome;

import cc.c3q.algo.evolve.fms.svc.PartTimetable;

public class NsgaObjectiveThree extends NsgaObjective
{
	protected final NsgaPartTimetable ptb;
	public NsgaObjectiveThree(NsgaPartTimetable ptb)
	{
		super();
		this.ptb = ptb.newInstance();
	}
	@Override
	public NsgaObjectiveThree newInstance()
	{
		return new NsgaObjectiveThree(ptb);
	}
	@Override
	public NsgaPartTimetable getPartTimetable()
	{
		return ptb;
	}
	@Override
	public IChromosome getFittestChromosome(Genotype population)
	{
		return population.getFittestChromosome();
	}
	@Override
	public double[] getCurrentObjective(PartTimetable ptb, int geneOperateIndex)
	{
		NsgaPartTimetable nsptb = (NsgaPartTimetable) ptb;
		long delayTime = nsptb.getTotalDelayTime();
		long endtime = nsptb.getEndtime();
		double totalenergy = nsptb.getDeviceEnergy() + nsptb.getTotalDeliverEnergy();
		double endFatigue = nsptb.getWorkerFatigue();
		double MaxFatigue = nsptb.getWorkerMaxFatigue();
		return new double[] {-endtime, -totalenergy, -MaxFatigue};
	}
	
	public String getDelayInfo(IChromosome chromosome)
	{
		return getDelayInfo(chromosome, chromosome.getGenes().length-1);
	}
	public String getDelayInfo(IChromosome chromosome, int geneOperateIndex)
	{
		this.getTotalObjective(chromosome, geneOperateIndex);
		
		StringBuilder sb = new StringBuilder();
		int partCount = ptb.manager.getPartCount();
		for(int i=0; i<partCount; i++)
		{
			String name = ptb.manager.getPartInfo(i).product;
			long expectTime = ptb.manager.getPartMission(i).expect;
			long endTime = ptb.getPartEndtime(i);
			long delayTime = ptb.getPartDelayTime(i);
			
			sb.append(String.format("%s 延时%3d，完成时间%3d，截止时间%3d\n", name, delayTime, endTime, expectTime));
		}
		return sb.toString();
	}
}
