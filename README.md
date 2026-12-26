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


