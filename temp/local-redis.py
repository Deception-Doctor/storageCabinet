#!/usr/bin/env python3
"""临时替身：只实现本系统用到的 Redis 命令，供本地联调验收，不用于任何正式环境。

Base 的 Redis 只监听集群内部地址（redis-ha-headless.infra.svc.cluster.local:6379），
Windows/WSL 侧连不上，登录会话无处存放。本文件在 127.0.0.1:6379 提供最小实现，
仅覆盖 StringRedisTemplate 的读写与过期语义，进程退出后内存即丢失。

用法：python3 temp/local-redis.py [端口]
"""

import socketserver
import sys
import threading
import time

STORE = {}
LOCK = threading.Lock()


def alive(key):
    item = STORE.get(key)
    if item is None:
        return None
    value, expire_at = item
    if expire_at is not None and expire_at <= time.time():
        STORE.pop(key, None)
        return None
    return item


def parse_command(buf):
    """解析一条 RESP 命令，返回 (参数列表, 剩余字节) 或 (None, buf) 表示数据不完整。"""
    if not buf.startswith(b"*"):
        return None, buf
    head, sep, rest = buf.partition(b"\r\n")
    if not sep:
        return None, buf
    try:
        count = int(head[1:])
    except ValueError:
        return None, buf
    args = []
    for _ in range(count):
        if not rest.startswith(b"$"):
            return None, buf
        length_line, sep, rest = rest.partition(b"\r\n")
        if not sep:
            return None, buf
        length = int(length_line[1:])
        if len(rest) < length + 2:
            return None, buf
        args.append(rest[:length])
        rest = rest[length + 2:]
    return args, rest


def bulk(value):
    if value is None:
        return b"$-1\r\n"
    return b"$" + str(len(value)).encode() + b"\r\n" + value + b"\r\n"


def run(args):
    name = args[0].decode(errors="ignore").upper()
    rest = args[1:]
    if name == "PING":
        return b"+PONG\r\n"
    if name in ("CLIENT", "SELECT", "AUTH", "SETNAME"):
        return b"+OK\r\n"
    if name == "HELLO":
        return b"-NOPROTO unsupported protocol version\r\n"
    if name in ("SET", "SETEX", "PSETEX"):
        key = rest[0]
        ttl = None
        if name == "SETEX":
            ttl = int(rest[1])
            value = rest[2]
        elif name == "PSETEX":
            ttl = int(rest[1]) / 1000.0
            value = rest[2]
        else:
            value = rest[1]
            flags = [a.decode(errors="ignore").upper() for a in rest[2:]]
            for index, flag in enumerate(flags):
                if flag == "EX":
                    ttl = int(rest[2 + index + 1])
                elif flag == "PX":
                    ttl = int(rest[2 + index + 1]) / 1000.0
        with LOCK:
            STORE[key] = (value, time.time() + ttl if ttl else None)
        return b"+OK\r\n"
    if name == "GET":
        with LOCK:
            item = alive(rest[0])
        return bulk(item[0] if item else None)
    if name == "DEL":
        removed = 0
        with LOCK:
            for key in rest:
                if STORE.pop(key, None) is not None:
                    removed += 1
        return b":" + str(removed).encode() + b"\r\n"
    if name == "EXISTS":
        with LOCK:
            found = sum(1 for key in rest if alive(key) is not None)
        return b":" + str(found).encode() + b"\r\n"
    if name in ("EXPIRE", "PEXPIRE"):
        with LOCK:
            item = alive(rest[0])
            if item is None:
                return b":0\r\n"
            seconds = int(rest[1]) / (1000.0 if name == "PEXPIRE" else 1)
            STORE[rest[0]] = (item[0], time.time() + seconds)
        return b":1\r\n"
    if name in ("TTL", "PTTL"):
        with LOCK:
            item = alive(rest[0])
        if item is None:
            return b":-2\r\n"
        if item[1] is None:
            return b":-1\r\n"
        left = item[1] - time.time()
        return b":" + str(int(left if name == "TTL" else left * 1000)).encode() + b"\r\n"
    if name == "INCR":
        with LOCK:
            item = alive(rest[0])
            current = int(item[0]) if item else 0
            current += 1
            STORE[rest[0]] = (str(current).encode(), item[1] if item else None)
        return b":" + str(current).encode() + b"\r\n"
    if name in ("KEYS", "SCAN"):
        pattern = rest[-1] if name == "KEYS" else rest[-1]
        if name == "SCAN":
            keys = [k for k in STORE if alive(k)]
            body = b"".join(bulk(k) for k in keys)
            return b"*2\r\n" + bulk(b"0") + b"*" + str(len(keys)).encode() + b"\r\n" + body
        keys = [k for k in STORE if alive(k) and (pattern == b"*" or pattern in k)]
        return b"*" + str(len(keys)).encode() + b"\r\n" + b"".join(bulk(k) for k in keys)
    return b"-ERR unknown command '" + args[0] + b"'\r\n"


class Handler(socketserver.BaseRequestHandler):
    def handle(self):
        buffer = b""
        while True:
            chunk = self.request.recv(65536)
            if not chunk:
                return
            buffer += chunk
            while True:
                args, buffer = parse_command(buffer)
                if args is None:
                    break
                if not args:
                    continue
                self.request.sendall(run(args))


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 6379
    with Server(("127.0.0.1", port), Handler) as server:
        print(f"local-redis listening on 127.0.0.1:{port}", flush=True)
        server.serve_forever()
