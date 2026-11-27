package cc.c3q.algo.evolve.fms.genesvc2;

import java.util.Arrays;
import java.util.List;

import org.jgap.Configuration;
import org.jgap.IChromosome;
import org.jgap.NaturalSelector;
import org.jgap.Population;
import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.nsga.tool.Util;

// 完全竞赛版竞标赛，每个选手都会加入比赛进行选拔，比赛规模（？选一）不是固定的
public class NTournamentSelector extends NaturalSelector
{
	private static final long serialVersionUID = -6562586404221140193L;
	
	public NTournamentSelector(Configuration a_config)
	{
		super(a_config);
	}
	
	@Override
	public void select(int a_howManyToSelect, Population a_from_population, Population a_to_population)
	{
		select(a_howManyToSelect, a_from_population, a_to_population, null);
	}
	public void select(int a_howManyToSelect, Population a_from_population, Population a_to_population, IChromosome[] lossers)
	{
		select(a_howManyToSelect, a_from_population.getChromosomes(), a_to_population.getChromosomes(), lossers);
	}
	public void select(int a_howManyToSelect, List<IChromosome> froms, List<IChromosome> tos, IChromosome[] lossers)
	{
		RandomGenerator rg = getConfiguration().getRandomGenerator();
		if(a_howManyToSelect >= froms.size()) {
			tos.addAll(froms);
		} else {
			IChromosome[] fs = new IChromosome[froms.size()];
			fs = froms.toArray(fs);

			Util.cardShuffling(rg, fs);
			IChromosome[] ts = tournamentSelect(fs, a_howManyToSelect, lossers);
			tos.addAll(Arrays.asList(ts));
		}
	}
	
	public static IChromosome[] tournamentSelect(IChromosome[] players, int winnerCount)
	{
		return tournamentSelect(players, winnerCount, null);
	}
	public static IChromosome[] tournamentSelect(IChromosome[] players, int winnerCount, IChromosome[] lossers)
	{
		if(players.length < winnerCount) {
			throw new IllegalArgumentException("players.length should not be less than winnerCount");
		}
		if(lossers!=null && lossers.length<players.length-winnerCount) {
			throw new IllegalArgumentException("lossers.length should not be less than (players.length-winnerCount)");
		}
		IChromosome[] winners = new IChromosome[winnerCount];
		int baseSize = 1 + players.length / winners.length;
		int moreCount = players.length % winners.length;
		int pfrom = 0, plosser = 0;
		for(int i=0; i<winners.length; i++)
		{
			if(i == moreCount) baseSize--;
			int wIndex = tournamentPlay(players, pfrom, baseSize);
			winners[i] = players[wIndex];
			if(lossers != null) {
				int k=pfrom, ed=pfrom+baseSize;
				for(; k<ed; k++) if(wIndex!=k) lossers[plosser++]=players[k];
			}
			pfrom += baseSize;
		}
		return winners;
	}
	public static int tournamentPlay(IChromosome[] players, int start, int len)
	{
		int winnerIndex = start;
		double winnerFitness = players[winnerIndex].getFitnessValue();
		for(int i=start+1, ed=start+len; i<ed; i++)
		{
			double playerFitness = players[i].getFitnessValue();
			if(playerFitness > winnerFitness) {
				winnerFitness = playerFitness;
				winnerIndex = i;
			}
		}
		return winnerIndex;
	}
	
	
	@Override
	protected void add(IChromosome a_chromosomeToAdd) throws UnsupportedOperationException
	{
		throw new UnsupportedOperationException("NTournamentSelector don't need to use this method.");
	}
	@Override
	public void empty()
	{
		// nothing to do
	}
	@Override
	public boolean returnsUniqueChromosomes()
	{
		return true;
	}
}
