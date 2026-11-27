package cc.c3q.algo.evolve.fms.bean;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jgap.IChromosome;

public class FMSCalcResult2
{
	public int populationSize;
	public long timeGenerate, timeConsume;
	public double[] sampleObjectives;
	public List<DataUnit> data;
	public List<IChromosome> pareto;
	
	public FMSCalcResult2() {super();}
	public FMSCalcResult2(int dataSize)
	{
		this(new ArrayList<FMSCalcResult2.DataUnit>(dataSize));
	}
	public FMSCalcResult2(List<DataUnit> data)
	{
		super();
		this.data = data;
	}
	
	public TimeFitness[] getTimeFitness()
	{
		return getTimeFitness(0);
	}
	public TimeFitness[] getTimeFitness(int start)
	{
		int len = data.size()-start;
		if(len < 0) len = 0;
		
		TimeFitness[] ret = new TimeFitness[len];
		for(int i=0; i<ret.length; i++)
		{
			DataUnit l = data.get(i+start);
			ret[i] = new TimeFitness(l.time, l.fitness,l.calcCount, l.objectives,l.finalObj,l.indicates);
		}
		return ret;
	}
	
	public static class DataUnit
	{
		public long time;
		public double[] objectives ,finalObj , indicates;
		public double mRate ,fitness ,calcCount,fittest;
//		public IChromosome fittest;

		public DataUnit() {super();}
		public DataUnit(long time,double mRate,double fitness,double calcCount, double[] objs ,double[] fal,double [] ins,double fittest) {
			super();
			this.time = time;
			this.mRate = mRate;
			this.fitness = fitness;
			this.finalObj = fal;
			this.calcCount = calcCount;
			this.objectives = objs;
			this.fittest = fittest;
			this.indicates = ins;
		}
		@Override
		public String toString() {
//			return "DataUnit [time=" + time + ",mRate = "+mRate+" ,fitness="+fitness+",calcCount=" + calcCount + ", objectives=" + Arrays.toString(objectives) + "]";

			return "DataUnit [time=" + time + ",mRate = "+mRate+" ,fitness="+fitness+",calcCount=" + calcCount+"]";
		}
	}
	// 向Web前端输出计算进度的类，由于业务逻辑变动，此时该类与 DataUnit 相同
	public static class TimeFitness extends DataUnit
	{
		public TimeFitness() {super();}
		public TimeFitness(long time,double fitness,double calcCount, double[] objs ,double[] fal,double [] ins)
		{
			super();
			this.time = time;
			this.mRate = mRate;
			this.fitness = fitness;
			this.finalObj = fal;
			this.calcCount = calcCount;
			this.objectives = objs;
			this.indicates = ins ;
		}
	}
}
