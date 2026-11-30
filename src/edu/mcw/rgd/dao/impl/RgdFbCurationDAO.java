package edu.mcw.rgd.dao.impl;

import edu.mcw.rgd.dao.DataSourceFactory;

import javax.sql.DataSource;

/**
 * RgdFbDAO for the curation tool that lists user messages and answers them:
 * the same methods, run on the production rgd_fb database (data source rgd_fb_prod).
 * The public forms that submit messages (Contact Us, Send Message) keep using RgdFbDAO and data source rgd_fb.
 */
public class RgdFbCurationDAO extends RgdFbDAO {

    @Override
    public DataSource getDataSource() throws Exception{
        return DataSourceFactory.getInstance().getRgdFbProdDataSource();
    }
}
