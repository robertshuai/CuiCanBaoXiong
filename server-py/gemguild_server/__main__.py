import argparse
import os
from aiohttp import web
from .app import create_app


def main() -> None:
    parser = argparse.ArgumentParser(description="GemGuild Python Standalone Server")
    parser.add_argument("--host", default=os.environ.get("HOST", "0.0.0.0"))
    parser.add_argument("--port", type=int, default=int(os.environ.get("PORT", "8080")))
    args = parser.parse_args()

    app = create_app()
    print(f"GemGuild Python Server listening on http://{args.host}:{args.port} (WebSocket: ws://{args.host}:{args.port}/ws)")
    web.run_app(app, host=args.host, port=args.port, print=None)


if __name__ == "__main__":
    main()
