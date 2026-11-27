"""Q-learning server for the adaptive neighbourhood selection of ENSGA-AOVNS.

The Java side (cc.c3q.algo.evolve.fms.genesvc2.AOVNSOperator) asks this server
which neighbourhood operator to apply next, and reports the resulting
(state, action, reward, next_state) transitions back so that the Q-table can be
updated online.

Endpoints
---------
POST /ovns/choose_action          -> {"action": int}
POST /ovns/batch_update_q_table    -> {"status": "success", "log_written": int}
POST /ovns/save_model              -> {"status": "success"}
GET  /health                       -> {"status": "ok"}

Run with:  python server.py
"""

import csv
import json
import logging
import os
import threading
import time

from flask import Flask, jsonify, request
from waitress import serve

from q_learning_agent import QLearningAgent

HOST = os.environ.get("OVNS_HOST", "0.0.0.0")
PORT = int(os.environ.get("OVNS_PORT", "5000"))
LOG_FILE = os.environ.get("OVNS_LOG_FILE", "ql_decision_log.csv")

STATE_SIZE = 4 * 4 * 4          # 4 levels for each of the 3 objectives
ACTION_SIZE = 3                 # vns_Swap, vns_Replace, vns_Change

LOG_COLUMNS = [
    "Gen", "StateID", "Progress", "MT_Rank", "TE_Rank", "MF_Rank",
    "Score_Swap", "Score_Replace", "Score_Change", "Choice",
]

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - [%(threadName)s] - %(message)s",
)

app = Flask(__name__)

log_buffer = []
log_lock = threading.Lock()
log_file = LOG_FILE


def _ensure_log_header():
    """Creates the decision log with its header on first use."""
    if os.path.exists(log_file):
        return
    with open(log_file, "w", newline="") as f:
        csv.writer(f).writerow(LOG_COLUMNS)


_ensure_log_header()

logging.info("Initializing the ENSGA-AOVNS Q-learning agent (state=%d, action=%d)",
             STATE_SIZE, ACTION_SIZE)
agent = QLearningAgent(action_size=ACTION_SIZE)


@app.route("/health", methods=["GET"])
def health():
    return jsonify({"status": "ok", "state_size": STATE_SIZE, "action_size": ACTION_SIZE})


@app.route("/ovns/choose_action", methods=["POST"])
def choose_action():
    data = request.get_json(silent=True)
    if not data or "state" not in data:
        return jsonify({"error": "Missing 'state' in request"}), 400

    state = int(data["state"])
    epsilon = float(data.get("epsilon", 0.1))
    action, scores = agent.choose_action(state, epsilon)

    if data.get("logThis"):
        with log_lock:
            log_buffer.append([
                data.get("gen", 0),
                state,
                "{:.4f}".format(float(data.get("progress", 0))),
                "{:.2f}".format(float(data.get("mt_rank", 0))),
                "{:.2f}".format(float(data.get("te_rank", 0))),
                "{:.2f}".format(float(data.get("mf_rank", 0))),
                "{:.4f}".format(float(scores[0])),
                "{:.4f}".format(float(scores[1])),
                "{:.4f}".format(float(scores[2])),
                int(action),
            ])

    return jsonify({"action": int(action)})


@app.route("/ovns/batch_update_q_table", methods=["POST"])
def batch_update_q_table():
    """Applies a batch of transitions and flushes the buffered decision log."""
    experiences = request.get_json(silent=True)
    if not isinstance(experiences, list):
        return jsonify({"error": "Invalid data format: a list of experiences is required"}), 400

    start = time.time()
    for exp in experiences:
        agent.update_q_value(exp["state"], exp["action"], exp["reward"], exp["next_state"])

    written = 0
    with log_lock:
        if log_buffer:
            written = len(log_buffer)
            try:
                with open(log_file, "a", newline="") as f:
                    csv.writer(f).writerows(log_buffer)
                log_buffer.clear()
            except OSError as exc:
                logging.error("Failed to write the decision log: %s", exc)

    if written:
        logging.info("Flushed %d decision rows in %.4fs", written, time.time() - start)

    return jsonify({"status": "success", "log_written": written})


@app.route("/ovns/save_model", methods=["POST"])
def save_model():
    """Saves the Q-table to a pickle file (used to persist a trained agent)."""
    data = request.get_json(silent=True) or {}
    filename = data.get("filename", "final_model.pkl")
    if not filename.endswith(".pkl"):
        filename += ".pkl"

    logging.info("Saving the Q-table to %s", filename)
    try:
        agent.save_pkl(filename)
        return jsonify({"status": "success", "message": "Model saved as " + filename})
    except OSError as exc:
        logging.error("Save failed: %s", exc)
        return jsonify({"status": "error", "message": str(exc)}), 500


if __name__ == "__main__":
    logging.info("======================================================")
    logging.info("ENSGA-AOVNS Q-learning server")
    logging.info("Listening on http://%s:%d/ovns/*", HOST, PORT)
    logging.info("Decision log: %s", os.path.abspath(log_file))
    logging.info("======================================================")
    serve(app, host=HOST, port=PORT, threads=8, ident=None)
