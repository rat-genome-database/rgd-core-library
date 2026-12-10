package edu.mcw.rgd.dao.impl;

import edu.mcw.rgd.dao.AbstractDAO;
import edu.mcw.rgd.dao.spring.*;
import edu.mcw.rgd.datamodel.MappedStrain;
import edu.mcw.rgd.datamodel.Strain;
import edu.mcw.rgd.datamodel.StrainFiles;
import edu.mcw.rgd.process.Utils;
import org.springframework.jdbc.core.SqlParameter;

import java.util.List;
import java.io.InputStream;
import java.sql.*;

/**
 * DAO code to query and update STRAINS table
 */
public class StrainDAO extends AbstractDAO {

    /**
     * get list of all active strains, for any species
     * @return list of Strain objects
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> getActiveStrains() throws Exception {
        String query = """
            SELECT s.*, r.species_type_key
            FROM strains s, rgd_ids r
            WHERE r.object_status='ACTIVE' AND r.rgd_id=s.rgd_id
            """;
        return executeStrainQuery(query);
    }

    /**
     * get strains associated with given rgd object
     * @param associatedObjectRgdId rgd id of associated object
     * @return List of Strain objects associated with another rgd object
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> getAssociatedStrains(int associatedObjectRgdId) throws Exception {
        String query = "select s.*, ri.species_type_key from rgd_strains_rgd rsr, strains s, rgd_ids ri\n" +
                "where rsr.rgd_id=? and rsr.strain_key=s.strain_key and s.rgd_id = ri.rgd_id" + hidePrivate("s.rgd_id");
        return executeStrainQuery(query, associatedObjectRgdId);
    }

    /**
     * get list of strains of given type
     * @param strainType one of strain types
     * @return List of Strain objects belonging to given type
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> getStrainsByType(String strainType) throws Exception {

        String query = "select s.*, ri.SPECIES_TYPE_KEY from STRAINS s, RGD_IDS ri\n" +
                "where strain_type_name_lc=? and s.rgd_id = ri.rgd_id" + hidePrivate("s.rgd_id");
        return executeStrainQuery(query, strainType.toLowerCase());

    }

    public int getStrainRgdIdByTaglessStrainSymbol(String taglessSymbol) throws Exception {
        String sql = "select s.*, ri.species_type_key from strains s, rgd_ids ri where s.rgd_id = ri.rgd_id and s.tagless_strain_symbol=?" + hidePrivate("s.rgd_id");
        List<Strain> strains = executeStrainQuery(sql,taglessSymbol);
        if (strains.isEmpty())
            return 0;
        return strains.get(0).getRgdId();
    }

    public Strain getActiveStrainByTaglessSymbol(String taglessSymbol, int speciesTypeKey) throws Exception {
        String sql = "SELECT s.*, r.species_type_key FROM strains s, rgd_ids r " +
                "WHERE r.rgd_id=s.rgd_id AND r.object_status='ACTIVE' AND r.species_type_key=? " +
                "AND s.tagless_strain_symbol=?";
        List<Strain> strains = executeStrainQuery(sql, speciesTypeKey, taglessSymbol);
        if (strains.isEmpty())
            return null;
        return strains.get(0);
    }

    /**
     * Look up an active strain from user-entered text. Strips HTML tags from
     * the input (so the displayed/exported form like "SHR.WKY-(&lt;i&gt;D12Rat1&lt;/i&gt;)/Tja"
     * works) and matches case-insensitively against the tagless strain symbol.
     * @param userInput user-entered strain symbol (may contain HTML tags)
     * @param speciesTypeKey species type key
     * @return matching Strain, or null if none
     */
    public Strain getActiveStrainBySymbolForUserInput(String userInput, int speciesTypeKey) throws Exception {
        if (userInput == null) return null;
        String stripped = userInput.replaceAll("<[^>]*>", "").trim();
        if (stripped.isEmpty()) return null;
        String sql = "SELECT s.*, r.species_type_key FROM strains s, rgd_ids r " +
                "WHERE r.rgd_id=s.rgd_id AND r.object_status='ACTIVE' AND r.species_type_key=? " +
                "AND LOWER(s.tagless_strain_symbol)=LOWER(?)";
        List<Strain> strains = executeStrainQuery(sql, speciesTypeKey, stripped);
        if (strains.isEmpty())
            return null;
        return strains.get(0);
    }

    public List<Strain> getActiveStrainsSortedBySymbol(String chr, long startPos, long stopPos, int mapKey) throws Exception {
        String query = """
            SELECT g.*, r.species_type_key
            FROM strains g, rgd_ids r, maps_data md
            WHERE r.object_status='ACTIVE' AND r.rgd_id=g.rgd_id AND md.rgd_id=g.rgd_id
              AND md.chromosome=? AND md.start_pos<=? AND md.stop_pos>=? AND md.map_key=?
            ORDER BY g.strain_symbol
            """;

        return executeStrainQuery(query, chr, stopPos, startPos, mapKey);
    }

    public List<MappedStrain> getActiveMappedStrainPositions(String chr, long startPos, long stopPos, int mapKey) throws Exception{
        String query = """
            SELECT s.*, r.species_type_key, s.strain_symbol AS symbol, md.*
            FROM strains s, rgd_ids r, maps_data md
            WHERE r.object_status='ACTIVE' AND r.rgd_id=s.rgd_id AND md.rgd_id=s.rgd_id
              AND md.chromosome=? AND md.start_pos<=? AND md.stop_pos>=? AND md.map_key=?
            ORDER BY md.start_pos
            """;
        return MappedStrainQuery.run(this, query, chr, stopPos, startPos, mapKey);
    }

    /**
     * get list of strains having given substring in the strain symbol
     * @param strainSymbol one of strain symbols
     * @return List of Strain objects belonging to given type
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> getSubStrains(String strainSymbol) throws Exception {

        String query = "select s.*, ri.SPECIES_TYPE_KEY from STRAINS s, RGD_IDS ri\n" +
                "where strain_symbol_lc like '" + strainSymbol.toLowerCase() + "/%' and s.rgd_id = ri.rgd_id and ri.object_status='ACTIVE'";
        return executeStrainQuery(query);
    }


    /**
     * get list of all strain files
     * @return list of strain files
     * @throws Exception when something really bad happens in spring framework
     */
    public List<StrainFiles> getStrainFiles() throws Exception{
        String query = "SELECT * FROM STRAIN_FILES";
        return StrainFilesQuery.execute(this, query);
    }


    /**
     * get list of active strains for those strains with chromosome positions on a given assembly
     * @param mapKey map key
     * @return List of Strain Objects
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> getMappedStrains(int mapKey) throws Exception{

        String query = """
            SELECT s.*, r.species_type_key
            FROM strains s, rgd_ids r
            WHERE EXISTS (
                SELECT 1 FROM maps_data m WHERE m.rgd_id=s.rgd_id AND m.map_key=?
            )
              AND s.rgd_id=r.rgd_id AND r.object_status='ACTIVE'
            """;
        return executeStrainQuery(query, mapKey);
    }


    /**
     * get strain by strain rgd id
     * @param rgdId strain rgd id
     * @return Strain object
     * @throws Exception when strain rgd id is invalid
     * @deprecated Exceptions should not be used as substitute for normal flow logic; NULL should be returned instead
     */
    public Strain getStrain(int rgdId) throws Exception {
        String query = "SELECT s.*,r.species_type_key FROM strains s, rgd_ids r where r.RGD_ID=s.RGD_ID and r.RGD_ID=?" + hidePrivate("s.rgd_id");
        List<Strain> strains = executeStrainQuery(query, rgdId);
        if (strains.size() == 0) {
            throw new StrainDAOException("Strain RGD:" + rgdId + " not found");
        }
        return strains.get(0);
    }

    /**
     * get strains by list of rgd ids
     * @param rgdIdsList
     * @return
     * @throws Exception
     */
    public List<Strain> getStrains(List<Integer> rgdIdsList) throws Exception {
        String query = "SELECT s.*,r.species_type_key FROM strains s, rgd_ids r "+
                "where r.RGD_ID=s.RGD_ID "+
                "and r.RGD_ID in ("+Utils.buildInPhrase(rgdIdsList)+")" + hidePrivate("s.rgd_id");
        return executeStrainQuery(query);
    }

    /**
     * get strain by strain key
     * @param strainKey strain key                    
     * @return Strain object
     * @throws Exception when something really bad happens in spring framework
     */
    public Strain getStrainByKey(int strainKey) throws Exception {
        String query = "SELECT s.*,r.species_type_key FROM strains s, rgd_ids r WHERE r.rgd_id=s.rgd_id AND s.strain_key=?" + hidePrivate("s.rgd_id");
        List<Strain> strains = executeStrainQuery(query, strainKey);
        return strains.size()==0 ? null : strains.get(0);
    }

    /**
     * get strain by strain symbol
     * @param strSymbol strain symbol
     * @return Strain object if match found, or null if no strain with such a symbol
     * @throws Exception when something really bad happens in spring framework
     */
    public Strain getStrainBySymbol(String strSymbol) throws Exception {
        String query = "SELECT s.*, r.species_type_key FROM strains s, rgd_ids r WHERE r.rgd_id=s.rgd_id AND " +
                "r.object_status='ACTIVE' AND s.strain_symbol_lc=?";
        List<Strain> strains = executeStrainQuery(query, strSymbol.toLowerCase());
        return strains.size()==0 ? null : strains.get(0);
    }

    /**
     * get active strains matching a symbol pattern using wildcard (LIKE) matching;
     * user wildcards (* or %) are converted to SQL % wildcards
     * @param symbolPattern strain symbol pattern (e.g. "SHR*" or "F344*")
     * @param speciesTypeKey species type key
     * @return list of matching Strain objects
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> getActiveStrainsBySymbolPattern(String symbolPattern, int speciesTypeKey) throws Exception {
        String pattern = symbolPattern.toLowerCase().replace('*', '%');
        if (!pattern.contains("%")) {
            pattern = "%" + pattern + "%";
        }
        String query = "SELECT s.*, r.species_type_key FROM strains s, rgd_ids r " +
                "WHERE r.rgd_id=s.rgd_id AND r.object_status='ACTIVE' AND r.species_type_key=? " +
                "AND s.strain_symbol_lc LIKE ? ORDER BY s.strain_symbol";
        return executeStrainQuery(query, speciesTypeKey, pattern);
    }

    public Strain getActiveStrainByAlias(String alias, int species) throws Exception{
        String query = "SELECT s.*, r.species_type_key from strains s, RGD_IDS r, ALIASES a where a.ALIAS_VALUE_LC=lower(?) and a.RGD_ID=s.RGD_ID and r.OBJECT_STATUS='ACTIVE' and s.RGD_ID=r.RGD_ID and r.SPECIES_TYPE_KEY=?";
        StrainQuery q = new StrainQuery(getDataSource(),query);
        q.declareParameter(new SqlParameter(Types.VARCHAR));
        q.declareParameter(new SqlParameter(Types.INTEGER));
        List<Strain> strains = q.execute(alias+"%",species);
        if (strains.isEmpty())
            return null;
        return strains.get(0);
    }

    public Strain getActiveStrainByAliasUsingLike(String alias, int species) throws Exception{
        String query = "SELECT s.*, r.species_type_key from strains s, RGD_IDS r, ALIASES a where a.ALIAS_VALUE_LC like lower('"+alias+"%') and a.RGD_ID=s.RGD_ID and r.OBJECT_STATUS='ACTIVE' and s.RGD_ID=r.RGD_ID and r.SPECIES_TYPE_KEY=?";
        StrainQuery q = new StrainQuery(getDataSource(),query);
//        q.declareParameter(new SqlParameter(Types.VARCHAR));
        q.declareParameter(new SqlParameter(Types.INTEGER));
        List<Strain> strains = q.execute(species);
        if (strains.isEmpty())
            return null;
        return strains.get(0);
    }

    /**
     * get list of active strains given rgd id is a marker to
     * @param rgdId rgd id
     * @return list of strains, possibly empty
     * @throws Exception when something really bad happens in spring framework
     */
    public List<Strain> isMarkerFor(int rgdId) throws Exception {

        String sql = "SELECT s.*, r.species_type_key FROM strains s, rgd_ids r, rgd_strains_rgd a "+
                "WHERE r.rgd_id=s.rgd_id AND r.object_status='ACTIVE' "+
                "AND a.rgd_id=? AND a.strain_key=s.strain_key";
        return executeStrainQuery(sql, rgdId);
    }

    /**
     * Update strain in the datastore based on rgdID
     *
     * @param strain Strain object
     * @throws Exception
     */
    public void updateStrain(Strain strain) throws Exception{

        String sql = "UPDATE strains SET strain_key=?, strain_symbol=?, strain_symbol_lc=LOWER(?), " +
                "full_name=?, full_name_lc=LOWER(?), strain=?, strain_lc=LOWER(?), substrain=?, substrain_lc=LOWER(?), "+
                "GENETICS=?,  INBRED_GEN=?, ORIGIN=?, COLOR=?, CHR_ALTERED=?, SOURCE=?, NOTES=?, strain_type_name_lc=LOWER(?), "+
                "IMAGE_URL=?, RESEARCH_USE=?, genetic_status=?, background_strain_rgd_id=?, "+
                "modification_method=?, tagless_strain_symbol=?, origination=?, description=? WHERE rgd_id=?";

        update(sql, strain.getKey(), strain.getSymbol(), strain.getSymbol(), strain.getName(), strain.getName(),
                strain.getStrain(), strain.getStrain(), strain.getSubstrain(), strain.getSubstrain(), strain.getGenetics(),
                strain.getInbredGen(), strain.getOrigin(), strain.getColor(), strain.getChrAltered(), strain.getSource(),
                strain.getNotes(), strain.getStrainTypeName(), strain.getImageUrl(), strain.getResearchUse(),
                strain.getGeneticStatus(), strain.getBackgroundStrainRgdId(), strain.getModificationMethod(),
                strain.getTaglessStrainSymbol(),strain.getOrigination(),strain.getDescription() ,strain.getRgdId());
    }

    /**
     * insert new strain object
     *
     * @param strain Strain object
     * @throws Exception
     */
    public void insertStrain(Strain strain) throws Exception{

        String sql = "INSERT INTO strains (strain_key, strain_symbol, strain_symbol_lc, " +
                "FULL_NAME, FULL_NAME_LC, STRAIN, STRAIN_LC, SUBSTRAIN, SUBSTRAIN_LC, GENETICS, INBRED_GEN, " +
                "ORIGIN, COLOR, CHR_ALTERED, SOURCE, NOTES, STRAIN_TYPE_NAME_LC, image_url, research_use, "+
                "genetic_status, background_strain_rgd_id, modification_method, tagless_strain_symbol,origination,description, rgd_id) " +
                "VALUES (?,?,LOWER(?), ?,LOWER(?),?,LOWER(?),?,LOWER(?),?,?, ?,?,?,?,?,LOWER(?),?,?, ?,?,?,?,?,?,?)";

        update(sql, this.getNextKey("STRAINS","STRAIN_KEY"), strain.getSymbol(), strain.getSymbol(),
                strain.getName(), strain.getName(), strain.getStrain(), strain.getStrain(),
                strain.getSubstrain(), strain.getSubstrain(), strain.getGenetics(), strain.getInbredGen(),
                strain.getOrigin(), strain.getColor(), strain.getChrAltered(), strain.getSource(), strain.getNotes(),
                strain.getStrainTypeName(), strain.getImageUrl(), strain.getResearchUse(), strain.getGeneticStatus(),
                strain.getBackgroundStrainRgdId(), strain.getModificationMethod(), strain.getTaglessStrainSymbol(),strain.getOrigination(),strain.getDescription() ,strain.getRgdId());
    }

    /**
     * insert new strain attachment
     *
     * @throws Exception
     */
    public void insertStrainAttachment(int strainId,String type,InputStream data,String contentType,String fileName,String login) throws Exception{

        String sql = "insert into strain_files(strain_id,file_type,file_data,content_type,file_name,modified_by) values (?,?,?,?,?,?) ";
        Connection conn = this.getDataSource().getConnection();
        PreparedStatement stmt = conn.prepareStatement(sql);
        stmt.setInt(1,strainId);
        stmt.setString(2,type);
        stmt.setBinaryStream(3,data);
        stmt.setString(4,contentType);
        stmt.setString(5,fileName);
        stmt.setString(6,login);

        stmt.execute();
        conn.close();
    }
    public void updateStrainAttachment(int strainId,String type,InputStream data,String contentType,String fileName,String login) throws Exception{

        String sql = "update strain_files set file_data =?,content_type=?,file_name=?,modified_by = ?,last_modified_date = LOCALTIMESTAMP(0) where strain_id = ? and file_type= ? ";
        Connection conn = this.getDataSource().getConnection();
        PreparedStatement stmt = conn.prepareStatement(sql);
        stmt.setBinaryStream(1,data);
        stmt.setString(2,contentType);
        stmt.setString(3,fileName);
        stmt.setString(4,login);
        stmt.setInt(5,strainId);
        stmt.setString(6,type);
        stmt.execute();
        conn.close();
    }
    public String getContentType(int rgdId,String type) throws Exception{
        String sql ="select content_type from strain_files where strain_id = ? and file_type = ?";
        return getStringResult(sql,rgdId,type);
    }
    public String getFileName(int rgdId,String type) throws Exception{
        String sql ="select file_name from strain_files where strain_id = ? and file_type = ?";
        return getStringResult(sql,rgdId,type);
    }
    public Blob getStrainAttachment(int rgdId, String type) throws Exception {
        String sql = "select file_data from strain_files where strain_id = ? and file_type = ?";
        try( Connection conn = this.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql) ) {
            stmt.setInt(1,rgdId);
            stmt.setString(2,type);
            try( ResultSet rs = stmt.executeQuery() ) {
                if (rs.next()) {
                    byte[] bytes = rs.getBytes("file_data");
                    return bytes==null ? null : new javax.sql.rowset.serial.SerialBlob(bytes);
                }
            }
        }
        return null;
    }
    public List<Strain> getStrainsByGroupId(int strain_group_id,int speciesTypeKey) throws Exception {
        String sql= "select s.*, ? as species_type_key from STRAINS s,ont_terms o,PHENOMINER_STRAIN_GROUP p "+
                "where p.strain_group_id=? and p.strain_ont_id = o.term_acc and s.STRAIN_SYMBOL = o.term" + hidePrivate("s.rgd_id");

        return executeStrainQuery(sql, speciesTypeKey,strain_group_id);
    }

    /// Strain query implementation helper
    public List<Strain> executeStrainQuery(String query, Object ... params) throws Exception {
        StrainQuery q = new StrainQuery(this.getDataSource(), query);
        return execute(q, params);
    }

    public List getStrainTypes() throws Exception{

        return StringListQuery.execute(this, "SELECT strain_type_name_lc FROM strain_types");
    }

    /**
     * get available strain modification methods
     * @return list of curator-approved modification methods
     * @throws Exception
     */
    public List<String> getModificationMethods() throws Exception{

        return StringListQuery.execute(this, "SELECT modification_method FROM strain_modification_methods");
    }

    /**
     * get all status entries for given strain sorted by relevance, i.e. most recent status is returned first
     * @param strainRgdId strain rgd id
     * @return strain status entries sorted by relevance
     * @throws Exception
     */
    public List<Strain.Status> getStatusLog(int strainRgdId) throws Exception {
        StrainStatusQuery q = new StrainStatusQuery(this.getDataSource(),
                "SELECT * FROM strain_status_log WHERE strain_rgd_id=? "+
                        "ORDER BY status_date DESC NULLS LAST, strain_status_log_key DESC");
        return execute(q, strainRgdId);
    }

    /**
     * insert a row into STRAIN_STATUS_LOG table
     * @param status Strain.Status object
     * @return value of STRAIN_STATUS_LOG_KEY
     * @throws Exception
     */
    public int insertStatusLog(Strain.Status status) throws Exception {

        status.key = getNextKeyFromSequence("STRAIN_STATUS_LOG_SEQ");
        String sql = "INSERT INTO strain_status_log (strain_status_log_key, strain_rgd_id, status_date, live_animals_y_n, "+
                "cryopreserved_embryo_y_n, cryopreserved_sperm_y_n, cryorecovery_y_n) VALUES(?,?,?,?,?,?,?)";
        update(sql, status.key, status.strainRgdId, status.statusDate,
                status.liveAnimals==null ? null : status.liveAnimals ? "Y" : "N",
                status.cryopreservedEmbryo==null ? null : status.cryopreservedEmbryo ? "Y" : "N",
                status.cryopreservedSperm==null ? null : status.cryopreservedSperm ? "Y" : "N",
                status.cryorecovery==null ? null : status.cryorecovery ? "Y" : "N");
        return status.key;
    }
    /**Returns strains by the strain symbol sorted in ascending order
     * */
    public List<Strain> getStrainsBySymbolAscSorted(List<Integer> rgdIdsList) throws Exception {
        String query = "SELECT s.*,r.species_type_key FROM strains s, rgd_ids r "+
                "where r.RGD_ID=s.RGD_ID "+
                "and r.RGD_ID in ("+Utils.buildInPhrase(rgdIdsList)+")" + hidePrivate("s.rgd_id") + " order by strain_symbol asc";
        return executeStrainQuery(query);
    }

    /**
     * returns list of active Strains by groupName
     * @param groupName group name such as HRDP,HS Founder etc
     * @return returns list of strains by the group name
     * @throws Exception
     */
    public List<Strain>getStrainsByGroupName(String groupName) throws Exception{
        List<Integer>strainIds = new VariantSampleGroupDAO().getVariantSamples(groupName);
        List<Strain>strains = getStrainsBySymbolAscSorted(strainIds);
        return strains;
    }

    /**
     * returns list of active Strains by groupName and subGroupName
     * @param groupName group name such as HRDP,HS Founder etc
     * @param subGroupName sub group name such as Divergent Classic Inbred Strains etc
     * @return returns list of strains by the group name and sub group name
     * @throws Exception
     */
    public List<Strain>getStrainsByGroupNameAndSubGroupName(String groupName, String subGroupName) throws Exception{
        List<Integer>strainIds = new VariantSampleGroupDAO().getVariantSamples(groupName,subGroupName);
        List<Strain>strains = getStrainsBySymbolAscSorted(strainIds);
        return strains;
    }

    public Strain getStrainBySymbolNew(String strSymbol) throws Exception {
        String query = "SELECT s.*, r.species_type_key FROM strains s, rgd_ids r WHERE r.rgd_id=s.rgd_id " +
                "AND s.strain_symbol_lc=?" + hidePrivate("s.rgd_id");
        List<Strain> strains = executeStrainQuery(query, strSymbol.toLowerCase());
        return strains.size()==0 ? null : strains.get(0);
    }
    //    returns strain rgdId based on the taglessSymbol
//    @param taglessSymbol can be given in any string format. It converts to lower case by default
    public int getStrainRgdIdByTaglessStrainSymbolNew(String taglessSymbol) throws Exception {
        String sql = "select s.*, ri.species_type_key from strains s, rgd_ids ri where s.rgd_id = ri.rgd_id and lower(s.tagless_strain_symbol)=?" + hidePrivate("s.rgd_id");
        List<Strain> strains = executeStrainQuery(sql,taglessSymbol.toLowerCase());
        if (strains.isEmpty())
            return 0;
        return strains.get(0).getRgdId();
    }

    /**
     * StrainDAOException should be thrown by StrainDAO methods to differentiate between ours and the framework's exceptions
     */
    public class StrainDAOException extends Exception {

        public StrainDAOException(String msg) {
            super(msg);
        }
    }
}