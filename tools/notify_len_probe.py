#!/usr/bin/env python3
"""Send one long type-7 message with 20-char blocks so user can see where it cuts."""
import asyncio, time
from bleak import BleakClient, BleakScanner

TX = "000033f3-0000-1000-8000-00805f9b34fb"
RX = "000033f4-0000-1000-8000-00805f9b34fb"
APP = "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d"

def pkt(op, *p):
    b = bytearray(20); b[0] = op
    for i, x in enumerate(p): b[1+i] = x & 0xFF
    return bytes(b)

class L:
    def __init__(self):
        self.client=None; self.pongs=[]; self.dev=None
    def on_n(self,_s,d):
        d=bytes(d)
        if d and d[0]==0x3A: self.pongs.append(d)
    async def wr(self, data):
        try: await self.client.write_gatt_char(TX, data, response=True)
        except Exception: await self.client.write_gatt_char(TX, data, response=False)
    async def drain(self):
        while self.pongs:
            p=self.pongs.pop(0)
            try:
                await self.wr(p); await self.wr(pkt(0x48,*APP.encode()[:18]))
            except Exception: break
    async def connect(self):
        for _ in range(4):
            devs=await BleakScanner.discover(timeout=10)
            self.dev=next((d for d in devs if "gtr" in (d.name or "").lower() or (d.address or "").upper().endswith(":7A")), None)
            if self.dev: break
            await asyncio.sleep(2)
        if not self.dev: return False
        self.client=BleakClient(self.dev, timeout=15)
        await self.client.connect()
        await self.client.start_notify(RX, self.on_n)
        await self.wr(pkt(0x48,*APP.encode()[:18]))
        await asyncio.sleep(1); await self.drain()
        return True

def notify_pkts(nl_id, ntype, title, content):
    id_b=nl_id.encode()[:15]; title_b=title.encode()[:17]; content_b=content.encode()
    ln=len(content_b)
    total = 3 if ln==0 else (ln//17+3 if ln%17 else ln//17+2)
    out=[]
    p1=bytearray(20); p1[0],p1[1],p1[2],p1[3],p1[4]=0x12,total,1,0,ntype
    p1[5:5+len(id_b)]=id_b; out.append(bytes(p1))
    p2=bytearray(20); p2[0],p2[1],p2[2]=0x12,total,2
    p2[3:3+len(title_b)]=title_b; out.append(bytes(p2))
    if ln==0:
        p3=bytearray(20); p3[0],p3[1],p3[2]=0x12,total,3; out.append(bytes(p3))
    else:
        off,pack=0,3
        while off<ln and pack<=total:
            chunk=content_b[off:off+17]
            p=bytearray(20); p[0],p[1],p[2]=0x12,total,pack
            p[3:3+len(chunk)]=chunk; out.append(bytes(p)); off+=17; pack+=1
    return out

async def main():
    link=L()
    if not await link.connect():
        print("NOT_FOUND"); return 1
    # 10 blocks of 20 chars: A0..A9 so user can say last visible block
    blocks = "".join(f"[{i}]" + chr(ord('A')+i)*17 for i in range(10))
    # blocks like [0]AAAAAAAAAAAAAAAAA[1]BBB... each block ~20 chars
    content = " ".join(f"{i}:{chr(ord('A')+i)*18}" for i in range(10))
    print(f"content len={len(content)}")
    print(content)
    pkts = notify_pkts(f"len{int(time.time())}", 7, "LenTest", content)
    print(f"packets={len(pkts)}")
    for p in pkts:
        await link.wr(p); await asyncio.sleep(0.12)
    await asyncio.sleep(0.5); await link.drain()
    print("SENT - check watch, tell me last visible block index 0-9")
    await asyncio.sleep(3)
    if link.client and link.client.is_connected: await link.client.disconnect()
    return 0

raise SystemExit(asyncio.run(main()))
