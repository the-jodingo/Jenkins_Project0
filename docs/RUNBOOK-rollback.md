# Runbook: roll back a bad Pizza Shop deploy

Use this when a deploy finished but the app is broken: the smoke test failed,
`/health` does not return 200, or users report errors.

## 1. Confirm the problem (1 minute)

```bash
curl -i http://<server>/health
curl -i http://<server>/api/pizzas
```

- `200` and `{"status":"ok"}`: the app is up. Look elsewhere (DNS, security group, your network).
- Anything else: continue.

## 2. Find the tags

On the server:

```bash
cat /opt/pizza-shop/current-tag    # what is running now
cat /opt/pizza-shop/previous-tag   # what ran before this deploy
sudo docker logs --tail 50 pizza-shop
```

Save the last 50 log lines for the postmortem.

## 3. Roll back (2 minutes)

From the repo, on the machine that runs Ansible:

```bash
cd ansible
ansible-playbook -i inventory.ini rollback.yml -e image_repo=<dockerhub-user>/pizza-shop
```

The playbook reads `previous-tag`, starts that image, and waits until
`/health` returns 200. To pick a tag yourself, add `-e image_tag=<tag>`.

## 4. Verify

```bash
curl -fsS http://<server>/health && echo OK
```

## 5. Follow up

- Mark the failed build in Jenkins (add a description: "rolled back").
- Open an issue with the log lines, the bad tag, and the time of the deploy.
- Fix forward on a branch; do not redeploy the bad tag.

## Manual fallback (no Ansible)

```bash
ssh ubuntu@<server>
TAG=$(cat /opt/pizza-shop/previous-tag)
sudo docker rm -f pizza-shop
sudo docker run -d --name pizza-shop --restart unless-stopped -p 80:8080 <dockerhub-user>/pizza-shop:$TAG
curl -fsS http://localhost/health
```
