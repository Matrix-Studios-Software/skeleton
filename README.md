# Skeleton

Skeleton is an extensive and easy-to-use framework that supports creating, destroying, and managing servers using the Docker framework.


> [!WARNING]
> This framework has been loosely tested and probably will not work as expected.

# Features

Skeleton has many unique features which allows people to hand the management side of servers over to the framework to ensure not only server health but server reliability. Some of the features that we are currently working towards are:

- [ ] Automatic container deployment
- [ ] Customizable templates for launching servers 
- [ ] Health monitoring for containers and performance management
- [ ] Automatic scaling of resources within given range
- [ ] Load balancer for application load
- [ ] Web security and authorization management
- [ ] More to come!

# How To Use

In order to use skeleton, you must first make a template of the type of server you will be creating. First, you must navigate to the file location that you have defined in the configuration for skeleton. Once you do this, you will see a folder called `targets` that you will place your server files into.

Once you have completed the first step, you can create a file called `template-config.json` and set it up. An example JSON configuration would look like this:

```yaml
{
    "id": "my-server",
    "name": "MyServerName",
    "space": 2048 #in MB
}
```

This configuration file is just the bare version of the configuration. If you want to enable replications and configure how the server will replication you must make a settings file for the replications.

You can do this by creating a new file called `replication-settings.json` and setting it up using the 3 fields that are shown below:

```yaml
{
  "maximumReplications": 10,
  "minimumReplications": 2,
  "replicationRate": 1
}
```

This will set an upper bound, `maximumRepications`, that the service will never exceed when launching new servers. It will also set a floor that the replications can never drop below for required services.

If you wanted to have multiple replications per invocation, you just change `replicationRate` to the amount you want. After this the server will identify the template and use it accordingly!

# Deploying

We deploy instances by web requests. The route you must use is `http://your-host:your-port/v1/deployment/images/{id}/launch`, sent with the admin token as `Authorization: Bearer <admin-token>`. You must also provide a `DeploymentTemplate` in the request body:
```yaml
{
  "templateId": "my-server",
  "exposedPort": 25565,
  "bindedPort": 25572,
  "hostName": "0.0.0.0"
}
```

This will launch an instance of `my-server` on the port `25572` with the host `0.0.0.0`.

# Hosted Servers

Hosted servers are long-lived servers owned by a user, such as a player's own Eaglercraft world. Each one is a row in Postgres plus one Docker container, and is reachable at `<slug>.<server-domain>`.

## Requirements

- Postgres, set with `database-url`, `database-user` and `database-password`
- Redis, set with `redis-host`, `redis-port` and `redis-password`
- A template in `targets/` whose image reads its world from `/data`. Templates built on `itzg/minecraft-server` also receive `MEMORY` as the heap size.

New configuration entries are added to `skeleton-configuration.yaml` with their defaults on startup.

| Entry | Default | Purpose |
| --- | --- | --- |
| `docker-host` | `unix:///var/run/docker.sock` | Docker daemon to manage. TLS is only used for `tcp://` hosts when `docker-cert` is a directory. |
| `server-data-path` | `/srv/skeleton/servers` | One folder per server, mounted at `/data`. Deleted servers move to `.trash` inside it. |
| `server-network` | `skeleton-mc` | Docker network the containers join. Created on startup if missing. |
| `server-domain` | `freeagler.host` | Used to build each server's address. |
| `server-memory-overhead-mb` | `512` | Added to the heap to get the container memory limit. |
| `server-max-memory-mb` | `8192` | Largest heap a server can request. |
| `server-max-cpu-cores` | `4.0` | Most CPU cores a server can request. |

If Skeleton itself runs in a container, mount `server-data-path` at the same path inside it, because Docker resolves bind mounts on the host.

## Routing

Containers are named `mc-<slug>` and publish no host ports. A reverse proxy on the same Docker network can route every address with one rule and no reloads:

```nginx
server {
    listen 443 ssl;
    server_name ~^(?<slug>[a-z0-9-]+)\.freeagler\.host$;
    resolver 127.0.0.11 valid=10s ipv6=off;

    location / {
        proxy_pass http://mc-$slug:25565;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_read_timeout 1h;
    }
}
```

## Authentication

Every route under `/v1` needs `Authorization: Bearer <token>`, with one of two kinds of token:

- **The admin token**, set with `admin-token`. It can use every route and act on any server.
- **A user token** issued by the panel's backend: a JWT signed with HS256 using `user-token-secret`. Its `sub` is the user's id, and that id becomes the `ownerId` of their servers. It must have `iss` equal to `user-token-issuer`, `aud` equal to `user-token-audience`, and an `exp`. Keep it short-lived, such as 15 minutes.

| Entry | Default | Purpose |
| --- | --- | --- |
| `admin-token` | `None` | At least 32 characters. While it is `None`, every admin route is refused. |
| `user-token-secret` | `None` | At least 32 bytes, shared with the panel's backend. While it is `None`, every user token is refused. |
| `user-token-issuer` | `https://eaglercrafthub.com` | Required `iss` of user tokens. |
| `user-token-audience` | `https://api.freeagler.host` | Required `aud` of user tokens. |
| `allowed-origins` | `https://eaglercrafthub.com` | Comma-separated origins allowed to call the API from a browser, such as `https://eaglercrafthub.com, http://localhost:3000`. A request with any other `Origin` is refused with `403`. |

A user token only ever sees its owner's servers. Another user's server answers `404`, exactly like one that does not exist. The image, container and Redis routes need the admin token, and a user token gets `403` there.

`allowed-origins` stops other websites from using the API from a visitor's browser. It cannot stop a script outside a browser, which can send any `Origin` it likes, so the tokens are what actually protect the API.

Only the routes the panel needs should be public. On `api.freeagler.host`, forward those and refuse the rest:

```nginx
server {
    listen 443 ssl;
    server_name api.freeagler.host;

    location ~ ^/v1/(servers|templates)(/|$) {
        proxy_pass http://skeleton:6969;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
    }

    location / {
        return 404;
    }
}
```

Reach the admin routes over the node's private network or an SSH tunnel, such as `ssh -L 6969:localhost:6969 <node>`.

## API

All routes are under `/v1` and use JSON. Errors are returned as `{"error": "..."}`.

| Method | Route | Description |
| --- | --- | --- |
| `GET` | `/templates` | Templates a server can be created from |
| `GET` | `/servers?ownerId=` | The caller's servers. The admin token lists every server, or one owner's with `ownerId`. |
| `POST` | `/servers` | Create and start a server |
| `GET` | `/servers/{id}` | One server |
| `POST` | `/servers/{id}/start` | Start a server |
| `POST` | `/servers/{id}/stop` | Stop a server gracefully, waiting up to 60 seconds |
| `POST` | `/servers/{id}/restart` | Restart a server |
| `DELETE` | `/servers/{id}` | Stop and remove a server, moving its data to `.trash` |

Creating a server with a user token:

```json
{
  "slug": "myworld",
  "templateId": "eagler-1.8.8",
  "memoryMb": 1024,
  "cpuCores": 1.0
}
```

The server belongs to the token's user. With the admin token, `ownerId` is required and sets the owner.

Every server route returns the server:

```json
{
  "id": "c9739ae5-6217-4f5d-974c-1ebb5d01dd0c",
  "ownerId": "user-1",
  "slug": "myworld",
  "address": "myworld.freeagler.host",
  "templateId": "eagler-1.8.8",
  "memoryMb": 1024,
  "cpuCores": 1.0,
  "desiredState": "running",
  "status": "running",
  "createdAt": 1798268539334
}
```

`desiredState` is what was last requested. `status` is the container's state from Docker, or `missing`. Every 30 seconds Skeleton starts, stops or recreates containers so they match `desiredState`.

# Console

Skeleton has an interactive console built in, so you can manage everything from the terminal it runs in. Build the jar and start it in a terminal on the node, inside `tmux` or `screen` so it keeps running after you disconnect:

```shell
./gradlew :server:buildFatJar
cd server/build/libs
java -jar server-all.jar
```

`skeleton-configuration.yaml` and the `targets` folder live next to the jar.

- **Tab completion:** Tab completes commands, server slugs, templates, containers, images and loggers.
- **History:** commands are kept in `.skeleton-history` next to the jar, and the arrow keys walk through them.
- **Arguments:** quote anything that contains spaces, such as `server exec myworld sh -c "ls /data"`.
- **Logs:** log lines from the rest of Skeleton print above the prompt instead of breaking the line you are typing. The request metrics are off by default. Turn them on with `loglevel skeleton.metrics info`.
- **Confirmations:** commands that delete or restart something ask before they act.
- **Shortcuts:** a group on its own lists it, so `servers` runs `server list`. `exit` and `quit` work like `stop`, and Ctrl+C clears the current line.
- **No terminal:** without a terminal, such as under systemd, the console closes on its own and Skeleton keeps running. `./gradlew :server:run` also works, but without tab completion or history.

`stop` shuts Skeleton down. Hosted servers are separate containers, so they keep running and players stay connected.

Every command, as shown by `help`:

```
General:
  help [group]               Show every command, or only one group's
  status                     Show the health of Skeleton, Docker, Redis and Postgres
  config                     Show the loaded configuration, with secrets hidden
  loglevel [logger] [level]  Show log levels, or change one, such as loglevel skeleton.metrics info
  reconcile                  Start, stop or recreate hosted servers to match their desired state now
  health                     Run the legacy replica health check now
  clear                      Clear the screen
  stop                       Shut down Skeleton. Hosted servers keep running
Server:
  server list [owner]                                            List hosted servers, or only one owner's
  server info <server>                                           Show everything about a hosted server
  server create <owner> <slug> <template> <memoryMb> [cpuCores]  Create and start a hosted server
  server start <server>                                          Start a hosted server
  server stop <server>                                           Stop a hosted server gracefully, waiting up to 60 seconds
  server restart <server>                                        Restart a hosted server
  server delete <server>                                         Delete a hosted server and move its world to the trash
  server logs <server> [lines]                                   Show the last lines of a hosted server's log, 50 by default
  server follow <server>                                         Stream a hosted server's log until you press Enter
  server stats <server>                                          Show a hosted server's CPU, memory, network and process use
  server cmd <server> <command...>                               Send a command to the Minecraft console through rcon-cli
  server exec <server> <program...>                              Run a program inside a hosted server's container
  server resize <server> <memoryMb> [cpuCores]                   Change a hosted server's memory and CPU, which recreates its container
  server recreate <server>                                       Recreate a hosted server's container, such as after a template rebuild. The world is kept
  server transfer <server> <owner>                               Give a hosted server to another owner
Template:
  template list                List templates, whether their image is built, and how many servers use them
  template info <template>     Show a template's image, folder and replication settings
  template rebuild <template>  Rebuild a template's image from its Dockerfile
  template reload              Load new templates from the targets folder and build their images
Container:
  container list [all]                List running Docker containers. Add all to include stopped ones
  container info <container>          Show a container's full Docker inspection
  container logs <container> [lines]  Show the last lines of a container's log, 50 by default
  container follow <container>        Stream a container's log until you press Enter
  container stats <container>         Show a container's CPU, memory, network and process use
  container start <container>         Start a container that Skeleton does not manage as a hosted server
  container stop <container>          Stop a container that Skeleton does not manage as a hosted server
  container restart <container>       Restart a container that Skeleton does not manage as a hosted server
  container kill <container>          Kill a container that Skeleton does not manage as a hosted server
  container remove <container>        Remove a container that Skeleton does not manage as a hosted server
Image:
  image list                                                              List Docker images
  image info <image>                                                      Show an image's details by tag or id
  image launch <template> <hostPort> [containerPort] [hostIp] [replicas]  Launch legacy replicas of a template. Use random for hostPort to pick one
Redis:
  redis ping            Check the Redis connection and its round trip time
  redis bindings        Show the legacy replica bindings stored in Redis
  redis clear-bindings  Delete every legacy replica binding from Redis. Containers keep running
Auth:
  auth status                    Show how API requests are authenticated
  auth token <userId> [minutes]  Create a user token for testing the API, valid for 15 minutes by default
  auth secret [bytes]            Generate a random value for admin-token or user-token-secret
Trash:
  trash list          List the worlds of deleted servers that are still in the trash
  trash purge [days]  Permanently delete trashed worlds older than a number of days, 7 by default. Use 0 for all
```

