/* Reconnecting feed. Sends the last sequence number so the server replays what was missed. */
function connectFeed(matchId, since, { onBall, onEvent, onState }) {
  let lastSeq = since;
  let delay = 500;
  function open() {
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
    const socket = new WebSocket(`${scheme}://${location.host}/ws?matchId=${encodeURIComponent(matchId)}&since=${lastSeq}`);
    socket.onopen = () => { delay = 500; onState(true); };
    socket.onmessage = (message) => {
      const data = JSON.parse(message.data);
      if (data.type !== 'ball') { onEvent(data.type, data.data); return; }
      if (data.seq <= lastSeq) return;   // duplicate
      lastSeq = data.seq;
      onBall(data);
    };
    socket.onclose = () => {
      onState(false);
      setTimeout(open, delay + Math.random() * 500);   // jitter avoids a reconnect stampede
      delay = Math.min(delay * 2, 10000);
    };
  }
  open();
}
