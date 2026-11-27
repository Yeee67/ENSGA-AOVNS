"""Tabular Q-learning agent used for the adaptive neighbourhood selection.

The state is the discretised objective ranking of the current solution
(4 x 4 x 4 = 64 states, one 4-level rank per objective) and the action is the
neighbourhood operator applied to that solution.
"""

import pickle

import numpy as np


class QLearningAgent:
    def __init__(self, action_size, alpha=0.2, gamma=0.6):
        self.state_size = 4 * 4 * 4
        self.action_size = action_size
        self.alpha = alpha      # learning rate
        self.gamma = gamma      # discount factor
        self.q_table = np.zeros((self.state_size, action_size))

    def choose_action(self, state, epsilon):
        """Epsilon-greedy action selection.

        Returns the chosen action and a copy of the Q-values of that state
        (the copy is used for logging, it must not alias the Q-table).
        """
        scores = self.q_table[state, :].copy()

        if np.random.rand() < epsilon:
            action = np.random.randint(self.action_size)
        else:
            action = np.random.choice(np.flatnonzero(scores == scores.max()))

        return action, scores

    def update_q_value(self, state, action, reward, next_state):
        """Standard Q-learning update."""
        old_value = self.q_table[state, action]
        next_max = np.max(self.q_table[next_state, :])
        self.q_table[state, action] = old_value + self.alpha * (
            reward + self.gamma * next_max - old_value
        )

    def save_pkl(self, file_path):
        """Serialises the whole agent (Q-table included)."""
        with open(file_path, "wb") as f:
            pickle.dump(self, f, protocol=4)
        print("Agent saved to {}".format(file_path))
