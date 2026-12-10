// Server List Ping Minecraft (protocole moderne, 1.7+) en TCP brut, sans dépendance.
const net = require("net");

function varInt(value) {
  const bytes = [];
  do {
    let b = value & 0x7f;
    value >>>= 7;
    if (value !== 0) b |= 0x80;
    bytes.push(b);
  } while (value !== 0);
  return Buffer.from(bytes);
}

function readVarInt(buf, offset) {
  let value = 0;
  let shift = 0;
  for (let i = 0; i < 5; i++) {
    if (offset + i >= buf.length) return null;
    const b = buf[offset + i];
    value |= (b & 0x7f) << shift;
    if ((b & 0x80) === 0) return { value, size: i + 1 };
    shift += 7;
  }
  throw new Error("VarInt trop long");
}

function packet(id, payload) {
  const body = Buffer.concat([varInt(id), payload]);
  return Buffer.concat([varInt(body.length), body]);
}

function ping(host, port, timeoutMs = 3000) {
  return new Promise((resolve, reject) => {
    const socket = net.createConnection({ host, port });
    let data = Buffer.alloc(0);
    const fail = (err) => {
      socket.destroy();
      reject(err);
    };
    socket.setTimeout(timeoutMs, () => fail(new Error("délai dépassé")));
    socket.on("error", fail);
    socket.on("connect", () => {
      const hostBuf = Buffer.from(host, "utf8");
      const portBuf = Buffer.alloc(2);
      portBuf.writeUInt16BE(port);
      const handshake = Buffer.concat([varInt(47), varInt(hostBuf.length), hostBuf, portBuf, varInt(1)]);
      socket.write(packet(0x00, handshake));
      socket.write(packet(0x00, Buffer.alloc(0)));
    });
    socket.on("data", (chunk) => {
      data = Buffer.concat([data, chunk]);
      try {
        const len = readVarInt(data, 0);
        if (!len || data.length < len.size + len.value) return;
        let offset = len.size;
        const id = readVarInt(data, offset);
        offset += id.size;
        const strLen = readVarInt(data, offset);
        offset += strLen.size;
        const json = JSON.parse(data.subarray(offset, offset + strLen.value).toString("utf8"));
        socket.destroy();
        resolve(json);
      } catch (err) {
        fail(err);
      }
    });
  });
}

module.exports = { ping };
