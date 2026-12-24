"""Our own jars, for both pack builders: one for every module that settings.gradle.kts includes, where the build puts it.

Counted from the build and not from a number: a module that is added or taken out changes both packs by itself, a module that was
not built is named, and a jar left in modules/ by another branch is not picked up.
"""

import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))


def modules():
    """(folder, mod id) of each included module; the id is made as in buildSrc's ascension.mod-conventions."""
    with open(os.path.join(ROOT, 'settings.gradle.kts'), encoding='utf-8') as handle:
        included = [p for line in handle if line.lstrip().startswith('include(') for p in re.findall(r'"(:modules:[^"]+)"', line.split('//')[0])]
    return [(os.path.join(ROOT, *p.strip(':').split(':')), '_'.join(['ascension'] + p.strip(':').split(':')[1:])) for p in included]


def built(version):
    """({jar name: path}, [names of jars the build has not made])."""
    found, missing = {}, []
    for folder, mod_id in modules():
        name = '%s-%s.jar' % (mod_id, version)
        path = os.path.join(folder, 'build', 'libs', name)
        if os.path.isfile(path):
            found[name] = path
        else:
            missing.append(name)
    return found, missing
