package cc.c3q.algo.evolve.fms.nsga.svc;

import java.util.ArrayList;
import java.util.List;

import cc.c3q.algo.evolve.fms.assemble.svc.AbPartTimetable;
import org.jgap.BulkFitnessFunction;
import org.jgap.IChromosome;
import org.jgap.Population;

import cc.c3q.algo.evolve.fms.nsga.tool.ParetoSort4;
import cc.c3q.algo.evolve.fms.nsga.tool.Unit;
import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import cc.c3q.thread.queue.QueueManager;
import cc.c3q.thread.queue.QueueThread;
import cc.c3q.thread.queue.ThreadQueueBuffer;
import cc.c3q.thread.queue.pool.ObjectPool;

public class NsgaBulkFitness2 extends BulkFitnessFunction
{
	private static final long serialVersionUID = -5730873437839370005L;
	
	public final double[][] referencePoints;
	public final NsgaObjective objective;
	public final QueueManager<ThreadQueueBuffer> threadManager;
	public final ParetoSort4<IChromosome> paretoSort;

	protected final QueueThread.Queue<QueueBuffer> queue;
	protected int geneOperateIndex = -1;
	
	public long calcCount = 0;
	public NsgaBulkFitness2(int popSize, int dimension, NsgaObjective objective, QueueManager<ThreadQueueBuffer> threadManager)
	{
		super();
		this.objective = objective;
		this.threadManager = threadManager;

		this.referencePoints = dimension<=0 ? null : Util.generateReferencePoints(dimension, 1+100/dimension);
		this.paretoSort = new ParetoSort4<IChromosome>(popSize*3, threadManager);
		this.queue = new QueueThread.Queue<QueueBuffer>();
		this.queue.pool = new ObjectPool<QueueBuffer>(t->(t!=null?t.reset():new QueueBuffer()));
	}
	public void poolReset()
	{
		this.paretoSort.poolReset();
		this.queue.pool.reset();
	}
	
	public int getGeneOperateIndex()
	{
		return this.geneOperateIndex;
	}
	public void setGeneOperateIndex(int index)
	{
		this.geneOperateIndex = index;
	}

	@Override
	public void evaluate(Population a_chromosomes)
	{
		long time = System.currentTimeMillis();
		ArrayList<Unit<IChromosome>> units = getUnits(a_chromosomes.getChromosomes());
		calcCount += units.size();
		
		int paretoLavel = referencePoints!=null ? calc(units) : calcSingle(units);
		units.clear();
		System.out.println(String.format("BulkFitness: %d %d %dms", paretoLavel, a_chromosomes.size(), System.currentTimeMillis()-time));
	}
	public ArrayList<Unit<IChromosome>> getUnits(List<IChromosome> chromosomes)
	{  //将染色体列表转换为 Unit 对象列表，并使用多线程并行计算每个染色体的目标函数值
		ArrayList<Unit<IChromosome>> units = new ArrayList<Unit<IChromosome>>(chromosomes.size());
		int count = 0;
		threadManager.setQueue(queue);
		for(IChromosome chromosome : chromosomes)
		{
			QueueBuffer buffer = queue.pool.alloc();
			buffer.geneOperateIndex = this.geneOperateIndex;
			buffer.sample = this.objective;
			buffer.in = chromosome;
			queue.inPush(buffer);
			count++;
		}
		try {
			while(count-- != 0)
			{
				QueueBuffer buffer = queue.donePoll();
				units.add(buffer.out);
				queue.pool.free(buffer);
			}
		} catch (InterruptedException e) { throw new IllegalStateException(e);}
		return units;
	}
	
	protected int calcSingle(List<Unit<IChromosome>> units)
	{
		units.sort((a,b)->
		{
			double va = a.values[0], vb = b.values[0];
			return -(va==vb ? 0 : va<vb ? -1 : 1);
		});
		int levelFitness = topFitness;
		double current = units.get(0).values[0];
		for(Unit<IChromosome> unit : units)
		{
			double val = unit.values[0];
			if(current != val) {current = val; levelFitness--;}
			unit.data.setFitnessValueDirectly(levelFitness+1/(2-val));
		}
		return 1 + topFitness - levelFitness;
	}
	protected int calc(List<Unit<IChromosome>> units)
	{
		double[] idealPoint = Util.getIdealPoint(units);	// idealPoint为负数
		if(idealPoint.length != referencePoints[0].length) throw new IllegalArgumentException();
		Util.ZeroToIdealPoint(units, idealPoint);
//		Util.normalizeMax(units);
		Util.normalizeZScore(units);
//		Util.normalizeLogZScore(units,1);

		List<List<Unit<IChromosome>>> sortedUnits = paretoSort.concurrentSort(units);
		if(topFitness <= sortedUnits.size()) throw new IllegalArgumentException();
		int levelFitness = topFitness;
		for(List<Unit<IChromosome>> list : sortedUnits)
		{
			double fitness = 0;
			for(Unit<IChromosome> unit : list)
			{
				double[] values = unit.values;
				double minDistance = Util.minDistance(referencePoints, values);
				fitness = levelFitness + 9/(10+minDistance);

				if(Double.isNaN(fitness)) throw new IllegalStateException();
				unit.data.setFitnessValueDirectly(fitness);
			}
			levelFitness--;
		}
		return sortedUnits.size();
	}
	
	public static double getTrueFitness(double fitness)
	{
		return fitness - (long)fitness;
	}
	
	public static final int topFitness = 100000;
	public static boolean isParetoBest(IChromosome chromosome)
	{
		return chromosome.getFitnessValue() > topFitness;
	}
	public static ArrayList<IChromosome> selectParetoBest(List<IChromosome> chromosomes)
	{
		ArrayList<IChromosome> best = new ArrayList<IChromosome>();
		for(IChromosome chromosome : chromosomes)
		{
			if(isParetoBest(chromosome)) best.add(chromosome);
		}
		return best;
	}
	public static int adjustNewParetoBest(List<IChromosome> chromosomes)
	{
		int maxFitness = Integer.MIN_VALUE;
		for(IChromosome chromosome : chromosomes)
		{
			int fitness = (int)chromosome.getFitnessValue();
			if(fitness > maxFitness) maxFitness = fitness;
		}
		maxFitness = topFitness - maxFitness;
		for(IChromosome chromosome : chromosomes)
		{
			double fitness = chromosome.getFitnessValue();
			chromosome.setFitnessValue(fitness + maxFitness);
		}
		return maxFitness;
	}
	
	protected static class QueueBuffer implements ThreadQueueBuffer
	{
		public int geneOperateIndex = -1;
		public NsgaObjective sample;
		public IChromosome in;
		public Unit<IChromosome> out;
		public NsgaObjective initCache(Object[] cache)
		{
			if(cache[0] == null) {
				cache[0] = sample.newInstance();
			}
			return (NsgaObjective) cache[0];
		}
		public boolean handle(Object[] cache)
		{
			NsgaObjective objective = initCache(cache);
			double[] values = null;

//			((AbPartTimetable)sample.getPartTimetable()).repairGene(in);//修复

			if(geneOperateIndex >= 0) {
				values = objective.getTotalObjective(in, geneOperateIndex);
			} else {

				values = objective.getTotalObjective(in);
			}
			this.out = new Unit<IChromosome>(in, values);
			return true;
		}
		public QueueBuffer reset()
		{
			geneOperateIndex = -1;
			sample = null;
			in = null; out = null;
			return this;
		}
	}
}