package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.*;

import cc.c3q.algo.evolve.fms.assemble.svc.AbPartTimetable;
import cc.c3q.algo.evolve.fms.bean.FMSOrder;
import cc.c3q.algo.evolve.fms.bean.FMSProcess;
import cc.c3q.algo.evolve.fms.bean.FMSResource;
import org.jgap.Configuration;
import org.jgap.FitnessFunction;
import org.jgap.IChromosome;
import org.jgap.Population;
import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

public class MutationPointExchange extends MutationConcurrentOperator {
	private static final long serialVersionUID = 8695844747513002526L;

	public MutationPointExchange(Configuration conf, FMSGeneTool geneTool) {
		super(conf, geneTool);
	}

	@Override
	public void operate(final Population a_population, @SuppressWarnings("rawtypes") final List a_candidateChromosomes) {
		long time = System.currentTimeMillis();
		int inSize = a_candidateChromosomes.size();

		super.operate(a_population, a_candidateChromosomes);

		int outSize = a_candidateChromosomes.size();
		System.out.println(String.format("MutationPointExchange: %d %d %dms", inSize, outSize, System.currentTimeMillis() - time));
	}

	@Override
	public void operate(IChromosome chromosome, ThreadCache cc) {
		operate(chromosome);
	}

	public void operate(IChromosome chromosome) {
		FixedShortGeneImpl gene = (FixedShortGeneImpl) chromosome.getGene(geneOperateIndex);

		short[] g = gene.mappingAllele();
		if (g.length % 3 != 0) throw new IllegalStateException("The gene length is not be triple");//。
		operateRight(g);

        		chromosome.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
	}

//	public void operateRight(final short[] g)//.
//	{
//		//操作右半部分基因，也就是零件号部分，采用两点互换法，并且保证各自的资源编码层序号相对位置不变
//		//更改完之后就是三层编码操作最后的零件号部分，采用两点互换法，并且保证各自的资源编码层和工人编码层序号相对位置不变
//		RandomGenerator rg = this.conf.getRandomGenerator();
//		FMSGeneTool gt = this.geneTool;
//		int segP = g.length / 3;
//		short t1 = 0, t2 = 0, t3 = 0;
//		int s1 = 0, s2 = 0, p = 0;
//
//		while (g[gt.oG(s1)] == g[gt.oG(s2)]) {
//			s1 = rg.nextInt(segP);
//			s2 = rg.nextInt(segP);
//		}
//
//		t1 = g[gt.oG(s1)];
//		t2 = g[gt.oG(s2)];
//		g[gt.oG(s1)] = t2;
//		g[gt.oG(s2)] = t1;
//		t1 = g[gt.mG(s1)];
//		t2 = g[gt.mG(s2)];
//		g[gt.mG(s1)] = t2;
//		g[gt.mG(s2)] = t1;
//		t1 = g[gt.wG(s1)];
//		t2 = g[gt.wG(s2)];
//		g[gt.wG(s1)] = t2;
//		g[gt.wG(s2)] = t1;
//
//		if (s1 < s2) {
//			p = s2;
//			t3 = g[gt.wG(s2)];
//			t2 = g[gt.mG(s2)];
//			t1 = g[gt.oG(s2)];
//			for (int i = s2 - 1; i > s1; i--)
//				if (g[gt.oG(i)] == t1) {
//					g[gt.mG(p)] = g[gt.mG(i)];
//					g[gt.wG(p)] = g[gt.wG(i)];
//					p = i;
//				}
//			g[gt.mG(p)] = t2;
//			g[gt.wG(p)] = t3;
//			p = s1;
//			t3 = g[gt.wG(s1)];
//			t2 = g[gt.mG(s1)];
//			t1 = g[gt.oG(s1)];
//			for (int i = s1 + 1; i < s2; i++)
//				if (g[gt.oG(i)] == t1) {
//					g[gt.mG(p)] = g[gt.mG(i)];
//					g[gt.wG(p)] = g[gt.wG(i)];
//					p = i;
//				}
//			g[gt.mG(p)] = t2;
//			g[gt.wG(p)] = t3;
//		} else {
//			p = s2;
//			t3 = g[gt.wG(s2)];
//			t2 = g[gt.mG(s2)];
//			t1 = g[gt.oG(s2)];
//			for (int i = s2 + 1; i < s1; i++)
//				if (g[gt.oG(i)] == t1) {
//					g[gt.mG(p)] = g[gt.mG(i)];
//					g[gt.wG(p)] = g[gt.wG(i)];
//					p = i;
//				}
//			g[gt.mG(p)] = t2;
//			g[gt.wG(p)] = t3;
//			p = s1;
//			t3 = g[gt.wG(s1)];
//			t2 = g[gt.mG(s1)];
//			t1 = g[gt.oG(s1)];
//			for (int i = s1 - 1; i > s2; i--)
//				if (g[gt.oG(i)] == t1) {
//					g[gt.mG(p)] = g[gt.mG(i)];
//					g[gt.wG(p)] = g[gt.wG(i)];
//					p = i;
//				}
//			g[gt.mG(p)] = t2;
//			g[gt.wG(p)] = t3;
//		}
//		((AbPartTimetable) geneTool.pTimetable).repairGene(g);
//
//	}
//}

	public void operateRight(final short[] g) //.
	{
		//操作右半部分基因，也就是零件号部分，采用两点互换法，并且保证各自的资源编码层序号相对位置不变
		//更改完之后就是三层编码操作最后的零件号部分，采用两点互换法，并且保证各自的资源编码层和工人编码层序号相对位置不变
		RandomGenerator rg = this.conf.getRandomGenerator();
		FMSGeneTool gt = this.geneTool;
		int segP = g.length/3;
		short t1 = 0, t2 = 0,t3=0;
		int s1 = 0, s2 = 0, p = 0; boolean flag =false;
		// 检查约束条件，确保交换后的零件顺序仍然满足前置关系
		while(g[gt.oG(s1)] == g[gt.oG(s2)] || flag == false){
			s1=rg.nextInt(segP);s2=rg.nextInt(segP);
			short [] gBefore = Arrays.copyOf(g,g.length);
			t1 = gBefore[gt.oG(s1)]; t2 = gBefore[gt.oG(s2)]; gBefore[gt.oG(s1)] = t2; gBefore[gt.oG(s2)] = t1;
			flag = ((AbPartTimetable)geneTool.pTimetable).checkPrejob(gBefore);
//			System.out.println("flag =="+flag );
//			else{System.out.println("只交换工序层，s1 为"+s1 + " s2为"+s2+"   s1 对应工件号为"+g[gt.oG(s2)]+"   s2 对应工件号为"+g[gt.oG(s1)]);
//				System.out.println(Arrays.toString(g));}
//				shuchu(g);
		}
		t1 = g[gt.oG(s1)]; t2 = g[gt.oG(s2)]; g[gt.oG(s1)] = t2; g[gt.oG(s2)] = t1;
		t1 = g[gt.mG(s1)]; t2 = g[gt.mG(s2)]; g[gt.mG(s1)] = t2; g[gt.mG(s2)] = t1;
		t1 = g[gt.wG(s1)]; t2 = g[gt.wG(s2)]; g[gt.wG(s1)] = t2; g[gt.wG(s2)] = t1;
		if(s1 < s2) {
			p = s2; t3 = g[gt.wG(s2)]; t2 = g[gt.mG(s2)]; t1 = g[gt.oG(s2)];
			for(int i=s2-1; i>s1; i--) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
			g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
			p = s1; t3 = g[gt.wG(s1)]; t2 = g[gt.mG(s1)]; t1 = g[gt.oG(s1)];
			for(int i=s1+1; i<s2; i++) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
			g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
		} else {
			p = s2; t3 = g[gt.wG(s2)]; t2 = g[gt.mG(s2)]; t1 = g[gt.oG(s2)];
			for(int i=s2+1; i<s1; i++) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
			g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
			p = s1; t3 = g[gt.wG(s1)]; t2 = g[gt.mG(s1)]; t1 = g[gt.oG(s1)];
			for(int i=s1-1; i>s2; i--) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
			g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
		}
//		shuchu(g);

		geneTool.checkGene(g);
	}
	private static void shuchu(short[] g) {
		int partSize = g.length / 3;
		for (int i = 0; i < 3; i++) {
			int start = i * partSize;
			int end = start + partSize;
			for (int j = start; j < end && j < g.length; j++) {
				System.out.print(g[j] + " ");
			}
			System.out.println();
		}System.out.println();}
}
