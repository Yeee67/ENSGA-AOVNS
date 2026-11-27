package cc.c3q.algo.evolve.fms.nsga.tool;

import org.uma.jmetal.qualityindicator.impl.hypervolume.PISAHypervolume;

import org.uma.jmetal.solution.Solution;

public class JMTool
{
    public static double calcHV(double[][] paretoFront)
    {
        int size = paretoFront.length, dimension = paretoFront[0].length;
        PISAHypervolume<Solution<?>> hypervolume = new PISAHypervolume<Solution<?>>();
//        PISAHypervolume hypervolume = new PISAHypervolume();
        return hypervolume.calculateHypervolume(paretoFront, size, dimension);
    }
}