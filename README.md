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

We deploy instances by web requests. The route you must use is `http://your-host:your-port/deployment/images/{id}/launch` You must also provide a `DeploymentTemplate` in the request body:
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

## API

All routes are under `/v1` and use JSON. Errors are returned as `{"error": "..."}`.

| Method | Route | Description |
| --- | --- | --- |
| `GET` | `/templates` | Templates a server can be created from |
| `GET` | `/servers?ownerId=` | Servers, optionally for one owner |
| `POST` | `/servers` | Create and start a server |
| `GET` | `/servers/{id}` | One server |
| `POST` | `/servers/{id}/start` | Start a server |
| `POST` | `/servers/{id}/stop` | Stop a server gracefully, waiting up to 60 seconds |
| `POST` | `/servers/{id}/restart` | Restart a server |
| `DELETE` | `/servers/{id}` | Stop and remove a server, moving its data to `.trash` |

Creating a server:

```json
{
  "ownerId": "user-1",
  "slug": "myworld",
  "templateId": "eagler-1.8.8",
  "memoryMb": 1024,
  "cpuCores": 1.0
}
```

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

These routes are not authenticated yet, so keep port 6969 private.


