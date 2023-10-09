package hu.blackbelt.judo.maven.plugin.api;

/*-
 * #%L
 * judo-version-updater-maven-plugin
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

public class MavenLog implements Log {

    final org.apache.maven.plugin.logging.Log log;

    public MavenLog(org.apache.maven.plugin.logging.Log log) {
        this.log = log;
    }

    public void debug(CharSequence content) {
        log.debug(content);
    }

    public void debug(CharSequence content, Throwable error) {
        log.debug(content, error);
    }

    public void debug(Throwable error) {
        log.debug(error);
    }

    public void info(CharSequence content) {
        log.info(content);
    }

    public void info(CharSequence content, Throwable error) {
        log.info(content, error);
    }

    public void info(Throwable error) {
        log.info(error);
    }

    public void warn(CharSequence content) {
        log.warn(content);
    }

    public void warn(CharSequence content, Throwable error) {
        log.warn(content, error);
    }

    public void warn(Throwable error) {
        log.warn(error);
    }

    public void error(CharSequence content) {
        log.error(content);
    }

    public void error(CharSequence content, Throwable error) {
        log.error(content, error);
    }

    public void error(Throwable error) {
        log.error(error);
    }

}
