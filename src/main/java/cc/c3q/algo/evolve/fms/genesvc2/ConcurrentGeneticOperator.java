package cc.c3q.algo.evolve.fms.genesvc2;

import cc.c3q.algo.evolve.fms.assemble.svc.AbPartTimetable;
import org.jgap.Configuration;
import org.jgap.IChromosome;

import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import cc.c3q.algo.evolve.fms.svc.PartTimetable;
import cc.c3q.thread.queue.QueueThread;
import cc.c3q.thread.queue.ThreadQueueBuffer;
import cc.c3q.thread.queue.pool.ObjectPool;

public abstract class ConcurrentGeneticOperator extends BaseGeneticOperator
{
	private static final long serialVersionUID = 1453040736113990129L;
	
	protected final QueueThread.Queue<QueueBuffer> queue;
	public ConcurrentGeneticOperator(Configuration conf, FMSGeneTool geneTool)
	{
		super(conf, geneTool);
		
		this.queue = new QueueThread.Queue<QueueBuffer>();
		this.queue.pool = new ObjectPool<QueueBuffer>(t->(t!=null?t.reset():new QueueBuffer()));
	}
	public void poolReset()
	{
		this.queue.pool.reset();
	}
	
	public abstract void operate(IChromosome chromosome1, IChromosome chromosome2, ThreadCache cc);
	
	protected static class QueueBuffer implements ThreadQueueBuffer
	{
		public ConcurrentGeneticOperator operator;
		public IChromosome in1, in2, out1, out2;
		public QueueBuffer() {reset();}
		protected ThreadCache initCache(Object[] cache)
		{
			ThreadCache cc = (ThreadCache) cache[0];
			if(cc == null) {
				cc = new ThreadCache();
				cache[0] = cc;
			}
			if(cc.temps==null || cc.temps[0].length<operator.geneLength) {
				cc.temps = new short[3][operator.geneLength];
			}
			if(cc.ptb == null) {
				cc.ptb = operator.geneTool.pTimetable.newInstance();
			}
			return cc;
		}
		public boolean handle(Object[] cache)
		{
			ThreadCache cc = initCache(cache);
			out1 = in1==null ? null : (IChromosome) in1.clone();
			out2 = in2==null ? null : (IChromosome) in2.clone();

			operator.operate(out1, out2, cc);
			return true;
		}
		public QueueBuffer reset()
		{
			operator = null;
			in1 = null; in2 = null;
			out1= null; out2= null;
			return this;
		}
	}
	
	public static class ThreadCache
	{
		public short[][] temps;
		public PartTimetable ptb;
	}
}
