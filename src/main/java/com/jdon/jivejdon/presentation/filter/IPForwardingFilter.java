/*
 * Copyright 2003-2009 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * 
 */
package com.jdon.jivejdon.presentation.filter;

import java.io.IOException;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;

public class IPForwardingFilter implements Filter {

	private static final String X_FORWARDED_FOR = "x-forwarded-for";

	private boolean enabled = true;

	@Override
	public void doFilter(ServletRequest srequest, ServletResponse response, FilterChain filterChain) throws IOException, ServletException {
		if (enabled) {
			HttpServletRequest request = (HttpServletRequest) srequest;
			// the real TCP peer: only a trusted proxy may speak for another client (#30)
			final String peer = request.getRemoteAddr();
			final String forwarded = request.getHeader(X_FORWARDED_FOR);

			if (forwarded != null && isTrustedProxy(peer)) {
				final String clientIp = firstValidIp(forwarded);
				if (clientIp != null) {
					filterChain.doFilter(new HttpServletRequestWrapper(request) {
						public String getRemoteAddr() {
							return clientIp;
						}

						public String getRemoteHost() {
							return clientIp;
						}
					}, response);

					return;
				}
			}
		}

		filterChain.doFilter(srequest, response);

	}

	// X-Forwarded-For may hold a chain "client, proxy1, proxy2": the left-most entry is the client
	private static String firstValidIp(String header) {
		String candidate = header.split(",")[0].trim();
		return isValidIp(candidate) ? candidate : null;
	}

	// loopback and RFC 1918 peers: the reverse proxies of a private deployment, such as the nginx in front of Tomcat
	private static boolean isTrustedProxy(String ip) {
		if (ip == null) {
			return false;
		}
		if (ip.equals("::1") || ip.equals("0:0:0:0:0:0:0:1")) {
			return true;
		}
		if (!isValidIpv4(ip)) {
			return false;
		}
		if (ip.startsWith("127.") || ip.startsWith("10.") || ip.startsWith("192.168.")) {
			return true;
		}
		if (ip.startsWith("172.")) {
			int second = Integer.parseInt(ip.substring(4, ip.indexOf('.', 4)));
			return second >= 16 && second <= 31;
		}
		return false;
	}

	private static boolean isValidIp(String ip) {
		return isValidIpv4(ip) || isValidIpv6(ip);
	}

	private static boolean isValidIpv4(String ip) {
		String[] parts = ip.split("\\.", -1);
		if (parts.length != 4) {
			return false;
		}
		for (String part : parts) {
			if (part.isEmpty() || part.length() > 3) {
				return false;
			}
			for (int i = 0; i < part.length(); i++) {
				if (!Character.isDigit(part.charAt(i))) {
					return false;
				}
			}
			if (Integer.parseInt(part) > 255) {
				return false;
			}
		}
		return true;
	}

	private static boolean isValidIpv6(String ip) {
		// hex digits and separators only, with at least one colon: no hostnames, so no DNS lookup happens later
		if (ip.indexOf(':') < 0) {
			return false;
		}
		for (int i = 0; i < ip.length(); i++) {
			char c = ip.charAt(i);
			if (!(c == ':' || c == '.' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'))) {
				return false;
			}
		}
		return true;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	@Override
	public void destroy() {
		// TODO Auto-generated method stub

	}

	@Override
	public void init(FilterConfig arg0) throws ServletException {
		// TODO Auto-generated method stub

	}
}
